package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

/**
 * 工单留言实体：报修学生、负责维修员、管理员围绕工单沟通。
 */
@TableName("order_comment")
public class OrderComment {
    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    public Long id;
    /** 所属工单 id；@JsonIgnore 避免暴露内部关联字段 */
    @JsonIgnore
    public Long orderId;
    /** 留言作者用户 id */
    public long authorId;
    /** 作者角色（STUDENT / WORKER / ADMIN） */
    public String authorRole;
    /** 留言内容 */
    public String content;
    /** 留言时间 */
    public LocalDateTime createdAt;
}
