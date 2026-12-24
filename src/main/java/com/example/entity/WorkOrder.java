package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("work_order")
public class WorkOrder {
    // MySQL 自增主键由 MyBatis-Plus 回填到实体。
    @TableId(type = IdType.AUTO)
    public Long id;
    public long studentId;
    public Category category;
    public Long skillId;
    public String skillRequest;
    @TableField(exist = false)
    public String skillName;
    // 紧急程度：NORMAL 普通 / URGENT 紧急 / CRITICAL 特急，默认 NORMAL。
    public Priority priority;
    public String room;
    // 联系电话与期望上门时间（选填）。
    public String contactPhone;
    public String expectTime;
    public String description;
    public Status status;
    public Long workerId;
    public DispatchState dispatchState;
    public LocalDateTime responseDueAt;
    public LocalDateTime offerDueAt;
    public LocalDateTime respondedAt;
    public LocalDateTime createdAt;
    public LocalDateTime updatedAt;

    // 非表字段：查询时回填展示名与评价状态，方便前端直接显示"谁报修 / 谁负责 / 是否已评价"。
    @TableField(exist = false)
    public String studentName;
    @TableField(exist = false)
    public String workerName;
    @TableField(exist = false)
    public Boolean reviewed;
    @TableField(exist = false)
    public Integer rating;

    public enum Category { ELECTRICAL, PLUMBING, AC, OTHER }
    public enum Priority { NORMAL, URGENT, CRITICAL }
    public enum Status { OPEN, ASSIGNED, IN_PROGRESS, DONE, CANCELLED }
    public enum DispatchState { OFFERED, MANUAL }
}
