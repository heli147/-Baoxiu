package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 登录会话实体，对应 user_session 表；token 直接作为主键保存。
 */
@TableName("user_session")
public class UserSession {
    /** 会话令牌，主键由应用生成后写入（INPUT 表示不自增） */
    @TableId(type = IdType.INPUT)
    public String token;
    /** 令牌所属用户 id */
    public Long userId;
    /** 会话创建时间，用于过期判断 */
    public LocalDateTime createdAt;
}
