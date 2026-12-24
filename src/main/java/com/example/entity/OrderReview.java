package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 工单评价实体，对应 order_review 表；一个已完成工单只能被评价一次。
 */
@TableName("order_review")
public class OrderReview {
    /** MySQL 自增主键，插入后回填。 */
    @TableId(type = IdType.AUTO)
    public Long id;
    /** 被评价的工单 id */
    public Long orderId;
    /** 评价学生用户 id */
    public long studentId;
    /** 评分 1~5 */
    public int rating;
    /** 评价文字（可为空） */
    public String comment;
    /** 评价时间 */
    public LocalDateTime createdAt;
}
