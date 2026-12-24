package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.WorkOrder;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * work_order 表的数据访问接口。
 *
 * <p>调用关系：OrderService → OrderMapper（BaseMapper&lt;WorkOrder&gt;，由 MyBatis-Plus 生成实现）
 * → work_order 表。</p>
 */
@Mapper
public interface OrderMapper extends BaseMapper<WorkOrder> {

    /** 管理端概览：一条 SQL 按状态分组统计工单数量，避免把全部工单加载进内存。 */
    @Select("SELECT status, COUNT(*) AS cnt FROM work_order GROUP BY status")
    List<Map<String, Object>> countGroupByStatus();
}
