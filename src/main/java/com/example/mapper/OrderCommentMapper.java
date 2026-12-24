package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.OrderComment;
import org.apache.ibatis.annotations.Mapper;

/**
 * order_comment 表的数据访问接口（工单留言）。
 */
@Mapper
public interface OrderCommentMapper extends BaseMapper<OrderComment> {
}
