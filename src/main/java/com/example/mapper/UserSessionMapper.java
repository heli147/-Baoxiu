package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.UserSession;
import org.apache.ibatis.annotations.Mapper;

/**
 * user_session 表的数据访问接口（登录会话令牌）。
 */
@Mapper
public interface UserSessionMapper extends BaseMapper<UserSession> {
}
