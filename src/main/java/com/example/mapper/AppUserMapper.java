package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.AppUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * app_user 表的数据访问接口，继承 MyBatis-Plus BaseMapper 获得通用增删改查能力。
 */
@Mapper
public interface AppUserMapper extends BaseMapper<AppUser> {
}
