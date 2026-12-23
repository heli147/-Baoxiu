package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.WorkOrder;
import org.apache.ibatis.annotations.Mapper;

// 持久层：上接 OrderService；继承 BaseMapper 获得 insert / selectById / selectList。
@Mapper
public interface OrderMapper extends BaseMapper<WorkOrder> {
}
