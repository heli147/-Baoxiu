package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.OrderComment;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderCommentMapper extends BaseMapper<OrderComment> {
}