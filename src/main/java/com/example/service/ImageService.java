package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.entity.OrderImage;
import com.example.entity.WorkOrder;
import com.example.mapper.OrderImageMapper;
import com.example.security.AuthService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import static com.example.entity.WorkOrder.Status.*;
import static com.example.security.AuthService.Role.*;
import static org.springframework.http.HttpStatus.*;

/**
 * 报修照片服务：文件以 UUID 名落本地 uploads 目录（原始文件名一律弃用，杜绝路径穿越），
 * 库中只存记录；/uploads/** 的静态映射见 WebConfig。
 */
@Service
public class ImageService {
    /** 单张图片大小上限：5MB。 */
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    /** 允许的图片扩展名白名单（小写，不含点）。 */
    private static final List<String> EXTENSIONS = List.of("jpg", "jpeg", "png", "gif", "webp");

    /** 工单图片表访问入口。 */
    private final OrderImageMapper mapper;
    /** 工单业务服务：复用工单存在性与参与者权限校验。 */
    private final OrderService orders;
    /** 账号与认证服务。 */
    private final AuthService identity;
    /** 图片落盘目录（绝对路径，已规范化）。 */
    private final Path dir;

    /**
     * 注入依赖并解析上传目录；app.upload-dir 未配置时默认使用当前目录下的 uploads。
     */
    public ImageService(OrderImageMapper mapper, OrderService orders, AuthService identity,
                        @Value("${app.upload-dir:uploads}") String uploadDir) {
        this.mapper = mapper;
        this.orders = orders;
        this.identity = identity;
        this.dir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /**
     * 上传报修 / 维修照片：仅工单参与者可传，且已结束（完工或取消）的工单不能再传；
     * 校验大小、Content-Type 与扩展名白名单后以 UUID 文件名落盘，再写库记录。
     */
    public OrderImage upload(AuthService.Actor actor, long orderId, MultipartFile file) {
        WorkOrder order = orders.assertParticipant(actor, orderId, "无权给该工单上传照片");
        // 报修学生本人可在工单结束前补传；当前负责维修员可在作业期间上传维修现场 / 完工照片。
        boolean studentOwner = actor.role() == STUDENT && order.studentId == actor.id();
        boolean workerOwner = actor.role() == WORKER && order.workerId != null && order.workerId == actor.id();
        if (!studentOwner && !workerOwner) {
            // 管理员虽能查看工单，但不能代替学生或维修员上传照片。
            throw new ResponseStatusException(FORBIDDEN, "只有报修学生本人或负责该工单的维修员能上传照片");
        }
        if (order.status == DONE || order.status == CANCELLED) {
            throw new ResponseStatusException(CONFLICT, "工单已结束，不能上传照片");
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "上传文件为空");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(BAD_REQUEST, "图片超过 5MB 限制");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new ResponseStatusException(BAD_REQUEST, "只能上传图片文件");
        }
        // 扩展名只取原始文件名最后一个点之后的部分，并限定在白名单内；落盘名另用 UUID 生成。
        String original = file.getOriginalFilename();
        int dot = original == null ? -1 : original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.contains(ext)) {
            throw new ResponseStatusException(BAD_REQUEST, "仅支持 jpg/png/gif/webp 图片");
        }
        String fileName = UUID.randomUUID() + "." + ext;
        try {
            // 目录不存在时自动创建；同名 UUID 冲突时直接覆盖。
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "图片保存失败");
        }
        // 磁盘写入成功后再插入数据库记录，记录中包含上传者、类型与大小。
        OrderImage image = new OrderImage();
        image.orderId = orderId;
        image.uploaderId = actor.id();
        image.fileName = fileName;
        image.contentType = contentType;
        image.sizeBytes = file.getSize();
        mapper.insert(image);
        return image;
    }

    /** 查询某工单的全部照片，仅工单参与者可查看，按上传顺序升序返回。 */
    public List<OrderImage> list(AuthService.Actor actor, long orderId) {
        orders.assertParticipant(actor, orderId, "无权查看该工单照片");
        return mapper.selectList(new QueryWrapper<OrderImage>()
            .eq("order_id", orderId)
            .orderByAsc("id"));
    }
}
