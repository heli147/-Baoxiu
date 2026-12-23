package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

@TableName("order_image")
public class OrderImage {
    @TableId(type = IdType.AUTO)
    public Long id;
    @JsonIgnore
    public Long orderId;
    public long uploaderId;
    public String fileName;
    public String contentType;
    public long sizeBytes;
    public LocalDateTime createdAt;
}
