package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

/**
 * 用户账号实体，对应 app_user 表（学生 / 维修员 / 管理员共用）。
 */
@TableName("app_user")
public class AppUser {
    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    public Long id;
    /** 登录用户名，唯一 */
    public String username;
    /** BCrypt 密码哈希；@JsonIgnore 避免任何接口把它序列化出去 */
    @JsonIgnore
    public String passwordHash;
    /** 角色：STUDENT / WORKER / ADMIN */
    public String role;
    /** 页面展示名 */
    public String displayName;
    /** 账号是否启用，false 表示被管理员禁用无法登录 */
    public Boolean enabled;
    /** 维修员擅长补充说明（学生 / 管理员为空） */
    public String skillNote;
    /** 注册时间 */
    public LocalDateTime createdAt;
}
