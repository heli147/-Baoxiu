package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.Notification;
import org.apache.ibatis.annotations.Mapper;

/**
 * notification 表的数据访问接口（站内通知的增查改）。
 */
@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {
}
