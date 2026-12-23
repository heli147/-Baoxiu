package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.OrderEvent;
import org.apache.ibatis.annotations.Mapper;

// 调用关系：OrderService → OrderEventMapper（BaseMapper<OrderEvent>）→ order_event 表
@Mapper
public interface OrderEventMapper extends BaseMapper<OrderEvent> {
}