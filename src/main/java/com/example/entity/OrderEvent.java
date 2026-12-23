package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

@TableName("order_event")
public class OrderEvent {
    // MySQL 自增主键，插入后由 MyBatis-Plus 回填。
    @TableId(type = IdType.AUTO)
    public Long id;
    // 关联工单编号：仅服务端写入与查询使用，不回显在历史接口的 JSON 中。
    @JsonIgnore
    public Long orderId;
    public long actorId;
    public String action;
    public WorkOrder.Status status;
    public String note;
    public LocalDateTime createdAt;
}