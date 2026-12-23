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

// 报修照片：文件以 UUID 名落本地 uploads 目录（原始文件名一律弃用，杜绝路径穿越），
// 库中只存记录；/uploads/** 的静态映射见 WebConfig。
@Service
public class ImageService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final List<String> EXTENSIONS = List.of("jpg", "jpeg", "png", "gif", "webp");

    private final OrderImageMapper mapper;
    private final OrderService orders;
    private final AuthService identity;
    private final Path dir;

    public ImageService(OrderImageMapper mapper, OrderService orders, AuthService identity,
                        @Value("${app.upload-dir:uploads}") String uploadDir) {
        this.mapper = mapper;
        this.orders = orders;
        this.identity = identity;
        this.dir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public OrderImage upload(AuthService.Actor actor, long orderId, MultipartFile file) {
        WorkOrder order = orders.assertParticipant(actor, orderId, "无权给该工单上传照片");
        // 报修学生本人可在工单结束前补传；当前负责维修员可在作业期间上传维修现场/完工照片。
        boolean studentOwner = actor.role() == STUDENT && order.studentId == actor.id();
        boolean workerOwner = actor.role() == WORKER && order.workerId != null && order.workerId == actor.id();
        if (!studentOwner && !workerOwner) {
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
        String original = file.getOriginalFilename();
        int dot = original == null ? -1 : original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.contains(ext)) {
            throw new ResponseStatusException(BAD_REQUEST, "仅支持 jpg/png/gif/webp 图片");
        }
        String fileName = UUID.randomUUID() + "." + ext;
        try {
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "图片保存失败");
        }
        OrderImage image = new OrderImage();
        image.orderId = orderId;
        image.uploaderId = actor.id();
        image.fileName = fileName;
        image.contentType = contentType;
        image.sizeBytes = file.getSize();
        mapper.insert(image);
        return image;
    }

    public List<OrderImage> list(AuthService.Actor actor, long orderId) {
        orders.assertParticipant(actor, orderId, "无权查看该工单照片");
        return mapper.selectList(new QueryWrapper<OrderImage>()
            .eq("order_id", orderId)
            .orderByAsc("id"));
    }
}
