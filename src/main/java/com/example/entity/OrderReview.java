package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("order_review")
public class OrderReview {
    // MySQL 自增主键，插入后回填。
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long orderId;
    public long studentId;
    public int rating;
    public String comment;
    public LocalDateTime createdAt;
}