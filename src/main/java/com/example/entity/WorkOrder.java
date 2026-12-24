package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 报修工单实体，对应 work_order 表，是系统的核心数据。
 *
 * <p>状态流转：OPEN（待接单）→ ASSIGNED（已接单）→ IN_PROGRESS（维修中）
 * → DONE（已完成）；OPEN 状态可被学生取消为 CANCELLED。DONE 且未评价的工单
 * 可被学生申请返修，重新回到 IN_PROGRESS。</p>
 */
@TableName("work_order")
public class WorkOrder {
    /** MySQL 自增主键由 MyBatis-Plus 回填到实体。 */
    @TableId(type = IdType.AUTO)
    public Long id;
    /** 报修学生用户 id */
    public long studentId;
    /** 报修类别 */
    public Category category;
    public Long skillId;
    public String skillRequest;
    @TableField(exist = false)
    public String skillName;
    // 紧急程度：NORMAL 普通 / URGENT 紧急 / CRITICAL 特急，默认 NORMAL。
    public Priority priority;
    /** 报修房间号 */
    public String room;
    /** 联系电话（选填）。 */
    public String contactPhone;
    /** 期望上门时间（选填）。 */
    public String expectTime;
    /** 故障描述 */
    public String description;
    /** 当前工单状态 */
    public Status status;
    /** 当前负责维修员用户 id，未接单时为 null */
    public Long workerId;
    public DispatchState dispatchState;
    public LocalDateTime responseDueAt;
    public LocalDateTime offerDueAt;
    public LocalDateTime respondedAt;
    public LocalDateTime nextDispatchAt;
    public LocalDateTime dispatchStartedAt;
    public boolean dispatchPaused;
    public LocalDateTime createdAt;
    /** 最后更新时间 */
    public LocalDateTime updatedAt;

    // 非表字段：查询时回填展示名与评价状态，方便前端直接显示"谁报修 / 谁负责 / 是否已评价"。
    /** 报修学生显示名（非数据库字段） */
    @TableField(exist = false)
    public String studentName;
    /** 负责维修员显示名（非数据库字段） */
    @TableField(exist = false)
    public String workerName;
    /** 是否已评价（非数据库字段） */
    @TableField(exist = false)
    public Boolean reviewed;
    /** 已评价时的评分（非数据库字段） */
    @TableField(exist = false)
    public Integer rating;

    /** 报修类别：ELECTRICAL 电路 / PLUMBING 水暖 / AC 空调 / OTHER 其他 */
    public enum Category { ELECTRICAL, PLUMBING, AC, OTHER }
    /** 紧急程度：NORMAL 普通 / URGENT 紧急 / CRITICAL 特急 */
    public enum Priority { NORMAL, URGENT, CRITICAL }
    /** 工单状态：OPEN 待接单 / ASSIGNED 已接单 / IN_PROGRESS 维修中 / DONE 已完成 / CANCELLED 已取消 */
    public enum Status { OPEN, ASSIGNED, IN_PROGRESS, DONE, CANCELLED }
    public enum DispatchState { OFFERED, RETRY, PAUSED, MANUAL }
}
