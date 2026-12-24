package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

/**
 * 站内通知实体，对应 notification 表；工单状态变化时推送给相关用户。
 */
@TableName("notification")
public class Notification {
    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    public Long id;
    /** 接收人用户 id；@JsonIgnore 隐藏内部字段，不暴露给前端 */
    @JsonIgnore
    public long userId;
    /** 通知类型，例如抢单、催单、返修等事件 */
    public String type;
    /** 关联工单 id，便于前端点击跳转 */
    public Long orderId;
    /** 通知正文 */
    public String content;
    /** 是否已读 */
    public boolean readFlag;
    /** 创建时间 */
    public LocalDateTime createdAt;
}
