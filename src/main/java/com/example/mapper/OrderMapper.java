package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.WorkOrder;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;

/**
 * work_order 表的数据访问接口。
 *
 * <p>调用关系：OrderService → OrderMapper（BaseMapper&lt;WorkOrder&gt;，由 MyBatis-Plus 生成实现）
 * → work_order 表。</p>
 */
@Mapper
public interface OrderMapper extends BaseMapper<WorkOrder> {
    @Select("SELECT * FROM work_order WHERE id = #{id} FOR UPDATE")
    WorkOrder lock(@Param("id") long id);

    String STANDARD_MATCH = """
        EXISTS (SELECT 1 FROM worker_skill ws
            WHERE ws.user_id = {0} AND ws.category = work_order.category)
        """;
    String MATCH = STANDARD_MATCH + """
        AND (work_order.category <> 'OTHER' OR EXISTS (SELECT 1 FROM worker_repair_skill wrs
            WHERE wrs.user_id = {0} AND wrs.skill_id = work_order.skill_id))
        """;

    String ELIGIBLE = "EXISTS (SELECT 1 FROM app_user u WHERE u.role='WORKER' AND u.enabled AND "
        + MATCH.replace("{0}", "u.id");

    default boolean canHandle(long workerId, long orderId) {
        return selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<WorkOrder>()
            .eq("id", orderId).apply(MATCH, workerId)) > 0;
    }

    @Select("SELECT COUNT(*) FROM app_user u WHERE u.role='WORKER' AND u.enabled AND "
        + "EXISTS (SELECT 1 FROM worker_skill ws WHERE ws.user_id=u.id AND ws.category=#{category}) "
        + "AND (#{category}<>'OTHER' OR EXISTS (SELECT 1 FROM worker_repair_skill wrs "
        + "WHERE wrs.user_id=u.id AND wrs.skill_id=#{skillId,jdbcType=BIGINT}))")
    int matchingWorkers(@Param("category") String category, @Param("skillId") Long skillId);

    @Select("SELECT category FROM worker_skill WHERE user_id = #{id} ORDER BY category")
    List<String> skills(@Param("id") long workerId);

    @Select("SELECT EXISTS(SELECT 1 FROM order_event WHERE order_id = #{id} AND actor_id = #{worker} AND action = 'DISPATCH')")
    boolean wasOffered(@Param("id") long orderId, @Param("worker") long workerId);

    @Select("SELECT COUNT(*) FROM work_order WHERE worker_id = #{id} AND status IN ('ASSIGNED','IN_PROGRESS')")
    long activeLoad(@Param("id") long workerId);

    @Select("SELECT COALESCE(AVG(r.rating),0) FROM order_review r JOIN work_order o ON o.id = r.order_id WHERE o.worker_id = #{id}")
    double averageRating(@Param("id") long workerId);

    /** 管理端概览：一条 SQL 按状态分组统计工单数量，避免把全部工单加载进内存。 */
    @Select("SELECT status, COUNT(*) AS cnt FROM work_order GROUP BY status")
    List<Map<String, Object>> countGroupByStatus();
}
