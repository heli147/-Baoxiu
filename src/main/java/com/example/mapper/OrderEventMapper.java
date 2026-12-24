package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.OrderEvent;
import org.apache.ibatis.annotations.Mapper;

/**
 * order_event 表的数据访问接口。
 *
 * <p>调用关系：OrderService → OrderEventMapper（BaseMapper&lt;OrderEvent&gt;）→ order_event 表。</p>
 */
@Mapper
public interface OrderEventMapper extends BaseMapper<OrderEvent> {
}
