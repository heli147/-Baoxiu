package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

// 工单留言：报修学生、负责维修员、管理员围绕工单沟通。
@TableName("order_comment")
public class OrderComment {
    @TableId(type = IdType.AUTO)
    public Long id;
    @JsonIgnore
    public Long orderId;
    public long authorId;
    public String authorRole;
    public String content;
    public LocalDateTime createdAt;
}