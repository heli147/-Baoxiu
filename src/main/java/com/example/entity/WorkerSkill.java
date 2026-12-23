package com.example.entity;

import com.baomidou.mybatisplus.annotation.TableName;

@TableName("worker_skill")
public class WorkerSkill {
    public Long userId;
    public String category;
}