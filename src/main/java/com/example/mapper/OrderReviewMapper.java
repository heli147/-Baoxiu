package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.dto.WorkerRatingStat;
import com.example.entity.OrderReview;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * order_review 表的数据访问接口，并包含评分统计相关的聚合查询。
 */
@Mapper
public interface OrderReviewMapper extends BaseMapper<OrderReview> {

    /** 评分榜：一条 SQL 按维修员分组求评价数与平均分，避免逐个维修员查询（N+1）。 */
    @Select("""
        SELECT wo.worker_id AS workerId, COUNT(vr.id) AS reviewCount,
               COALESCE(AVG(vr.rating), 0) AS averageRating
        FROM work_order wo
        JOIN order_review vr ON vr.order_id = wo.id
        WHERE wo.worker_id IS NOT NULL
        GROUP BY wo.worker_id
        """)
    @ConstructorArgs({
        @Arg(column = "workerId", javaType = long.class),
        @Arg(column = "reviewCount", javaType = long.class),
        @Arg(column = "averageRating", javaType = double.class)
    })
    List<WorkerRatingStat> aggregateByWorker();

    /** 单个维修员的评价数与平均分（无评价时返回 0 / 0.0）。 */
    @Select("""
        SELECT #{workerId} AS workerId, COUNT(vr.id) AS reviewCount,
               COALESCE(AVG(vr.rating), 0) AS averageRating
        FROM work_order wo
        LEFT JOIN order_review vr ON vr.order_id = wo.id
        WHERE wo.worker_id = #{workerId}
        """)
    @ConstructorArgs({
        @Arg(column = "workerId", javaType = long.class),
        @Arg(column = "reviewCount", javaType = long.class),
        @Arg(column = "averageRating", javaType = double.class)
    })
    WorkerRatingStat aggregateForWorker(@Param("workerId") long workerId);

    /** 管理端概览：评价总数与平均分，由数据库聚合，不再把全部评价行加载进内存。 */
    @Select("SELECT COUNT(*) AS total, COALESCE(AVG(rating), 0) AS avgRating FROM order_review")
    Map<String, Object> reviewSummary();
}
