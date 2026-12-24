package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.WorkerSkill;
import org.apache.ibatis.annotations.Mapper;

/**
 * worker_skill 表的数据访问接口（维修员擅长类别）。
 */
@Mapper
public interface WorkerSkillMapper extends BaseMapper<WorkerSkill> {
}
