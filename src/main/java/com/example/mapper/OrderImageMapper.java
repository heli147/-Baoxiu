package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.OrderImage;
import org.apache.ibatis.annotations.Mapper;

/**
 * order_image 表的数据访问接口（工单现场照片）。
 */
@Mapper
public interface OrderImageMapper extends BaseMapper<OrderImage> {
}
