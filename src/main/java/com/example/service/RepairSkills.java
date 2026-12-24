package com.example.service;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class RepairSkills implements ApplicationRunner {
    private final JdbcTemplate db;

    public RepairSkills(JdbcTemplate db) {
        this.db = db;
    }

    public record Skill(long id, String name) {}
    public record Terms(long id, String name, List<String> aliases) {}
    public record Entry(long id, String name, List<String> aliases, List<Long> workerIds) {}
    public record Worker(long id, String displayName, String username, boolean enabled) {}

    public List<Skill> list() {
        return db.query("SELECT id, name FROM repair_skill ORDER BY id",
            (rs, row) -> new Skill(rs.getLong("id"), rs.getString("name")));
    }

    public List<Terms> catalog() {
        return list().stream().map(skill -> new Terms(skill.id(), skill.name(),
            db.queryForList("SELECT label FROM repair_skill_term WHERE skill_id=? AND canonical=FALSE ORDER BY label",
                String.class, skill.id()))).toList();
    }

    public List<Entry> entries() {
        return catalog().stream().map(skill -> new Entry(skill.id(), skill.name(), skill.aliases(),
            db.queryForList("SELECT user_id FROM worker_repair_skill WHERE skill_id=? ORDER BY user_id",
                Long.class, skill.id()))).toList();
    }

    public List<Worker> workers() {
        return db.query("SELECT id, display_name, username, enabled FROM app_user WHERE role='WORKER' ORDER BY id",
            (rs, row) -> new Worker(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4)));
    }

    public Skill require(Long id) {
        if (id == null) throw new ResponseStatusException(BAD_REQUEST, "请选择维修技能");
        return db.query("SELECT id, name FROM repair_skill WHERE id=?",
            (rs, row) -> new Skill(rs.getLong(1), rs.getString(2)), id).stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST, "维修技能不存在，请刷新技能列表"));
    }

    public List<String> names(long workerId) {
        return db.queryForList("""
            SELECT s.name FROM repair_skill s JOIN worker_repair_skill w ON w.skill_id=s.id
            WHERE w.user_id=? ORDER BY s.id
            """, String.class, workerId);
    }

    public List<String> parse(String text) {
        if (text == null || text.isBlank()) return List.of();
        Set<String> labels = new LinkedHashSet<>();
        for (String part : text.split("[、，,；;\\r\\n]+")) {
            String label = part.strip();
            if (!label.isEmpty()) labels.add(label);
        }
        if (labels.size() > 10) throw new ResponseStatusException(BAD_REQUEST, "最多添加 10 个技能");
        return List.copyOf(labels);
    }

    public void replaceWorkerSkills(long worker, List<String> labels) {
        Set<Long> ids = new LinkedHashSet<>();
        for (String label : labels) {
            Long existing = findTerm(label);
            ids.add(existing == null ? create(label, List.of()).id() : existing);
        }
        db.update("DELETE FROM worker_repair_skill WHERE user_id=?", worker);
        for (long id : ids) {
            db.update("INSERT INTO worker_repair_skill(user_id,skill_id) VALUES (?,?)", worker, id);
        }
    }

    @Transactional
    public void setMember(long skillId, long workerId, boolean member) {
        require(skillId);
        var ids = db.queryForList("SELECT id FROM app_user WHERE id=? AND role='WORKER' FOR UPDATE", Long.class, workerId);
        if (ids.isEmpty()) throw new ResponseStatusException(BAD_REQUEST, "请选择维修员账号");
        if (member) {
            db.update("INSERT IGNORE INTO worker_skill(user_id,category) VALUES (?,'OTHER')", workerId);
            db.update("INSERT IGNORE INTO worker_repair_skill(user_id,skill_id) VALUES (?,?)", workerId, skillId);
        } else {
            db.update("DELETE FROM worker_repair_skill WHERE user_id=? AND skill_id=?", workerId, skillId);
            db.update("""
                DELETE FROM worker_skill WHERE user_id=? AND category='OTHER'
                  AND NOT EXISTS (SELECT 1 FROM worker_repair_skill WHERE user_id=?)
                """, workerId, workerId);
        }
        db.update("UPDATE app_user SET skill_note=NULL WHERE id=?", workerId);
    }

    @Transactional
    public Skill create(String name, List<String> aliases) {
        name = validLabel(name);
        db.update("INSERT INTO repair_skill(name) VALUES (?)", name);
        long id = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        saveTerms(id, name, aliases);
        return new Skill(id, name);
    }

    @Transactional
    public Skill update(long id, String name, List<String> aliases) {
        require(id);
        name = validLabel(name);
        db.update("UPDATE repair_skill SET name=? WHERE id=?", name, id);
        db.update("DELETE FROM repair_skill_term WHERE skill_id=?", id);
        saveTerms(id, name, aliases);
        return new Skill(id, name);
    }

    private void saveTerms(long id, String name, List<String> aliases) {
        Set<String> keys = new LinkedHashSet<>();
        keys.add(key(name));
        try {
            insertTerm(id, name, true);
            for (String alias : aliases) {
                String label = validLabel(alias);
                if (keys.add(key(label))) insertTerm(id, label, false);
            }
        } catch (DuplicateKeyException conflict) {
            throw new ResponseStatusException(CONFLICT, "技能名称或别名已被其他技能使用");
        }
    }

    private void insertTerm(long id, String label, boolean canonical) {
        db.update("INSERT INTO repair_skill_term(term, label, skill_id, canonical) VALUES (?,?,?,?)",
            key(label), label, id, canonical);
    }

    public Long findTerm(String label) {
        return db.queryForList("SELECT skill_id FROM repair_skill_term WHERE term=?", Long.class, key(label))
            .stream().findFirst().orElse(null);
    }

    private static String validLabel(String label) {
        if (label == null || label.isBlank() || label.strip().length() > 30
            || label.matches("(?s).*[、，,；;\\r\\n].*") || key(label).length() > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "每项技能或别名须为 1 至 30 字，且不能包含分隔符");
        }
        return label.strip();
    }

    private static String key(String value) {
        return Normalizer.normalize(value.strip(), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
            .replaceAll("(?U)\\s+", "");
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (list().isEmpty()) {
            create("开锁", List.of("门锁维修", "锁具维修", "换锁"));
            create("疏通", List.of("马桶疏通", "下水道堵塞", "管道疏通"));
            create("换纱窗", List.of("纱窗维修", "纱窗更换"));
            create("门窗维修", List.of("门窗五金", "窗户维修"));
            create("家具维修", List.of("衣柜维修", "桌椅维修", "床架维修"));
            create("网络维修", List.of("网络故障", "网线维修"));
            create("热水器维修", List.of("热水器故障"));
        }
        var legacy = db.query("""
            SELECT u.id, u.skill_note FROM app_user u JOIN worker_skill w ON w.user_id=u.id AND w.category='OTHER'
            WHERE u.role='WORKER' AND u.skill_note IS NOT NULL
            """, (rs, row) -> java.util.Map.entry(rs.getLong(1), rs.getString(2)));
        for (var entry : legacy) {
            List<String> labels = java.util.Arrays.stream(entry.getValue().split("[、，,；;\\r\\n]+"))
                .map(String::strip).filter(label -> !label.isEmpty() && label.length() <= 30)
                .limit(10).toList();
            if (!labels.isEmpty() && names(entry.getKey()).isEmpty()) replaceWorkerSkills(entry.getKey(), labels);
            // Preserve legacy notes until the account's skills are next edited.
        }
    }
}
