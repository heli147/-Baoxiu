package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.WorkOrder;
import org.apache.ibatis.annotations.Mapper;

// 调用关系：OrderService → OrderMapper（BaseMapper<WorkOrder>，由 MyBatis-Plus 生成实现）→ work_order 表
@Mapper
public interface OrderMapper extends BaseMapper<WorkOrder> {
}