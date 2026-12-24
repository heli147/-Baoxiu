package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

/**
 * 工单现场照片实体，对应 order_image 表。
 */
@TableName("order_image")
public class OrderImage {
    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    public Long id;
    /** 所属工单 id（@JsonIgnore 隐藏内部关联） */
    @JsonIgnore
    public Long orderId;
    /** 上传者用户 id */
    public long uploaderId;
    /** 落盘后的文件名（UUID 命名） */
    public String fileName;
    /** 文件 MIME 类型，如 image/png */
    public String contentType;
    /** 文件大小（字节） */
    public long sizeBytes;
    /** 上传时间 */
    public LocalDateTime createdAt;
}
