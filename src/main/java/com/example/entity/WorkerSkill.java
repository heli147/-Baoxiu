package com.example.entity;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 维修员擅长类别实体，对应 worker_skill 表（一个维修员可有多条类别记录）。
 */
@TableName("worker_skill")
public class WorkerSkill {
    /** 维修员用户 id */
    public Long userId;
    /** 擅长类别枚举名（ELECTRICAL / PLUMBING / AC / OTHER） */
    public String category;
}
