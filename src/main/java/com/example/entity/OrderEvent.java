package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

/**
 * 工单历史事件表：一条工单对应多条事件记录（一对多，order_id 外键关联 work_order.id）。
 */
@TableName("order_event")
public class OrderEvent {
    /** 自增主键，事件编号，由数据库生成 */
    @TableId(type = IdType.AUTO)
    public Long id;
    /** 关联工单编号；@JsonIgnore 让它不出现在历史接口的 JSON 响应里（仅用于保存与查询） */
    @JsonIgnore
    public Long orderId;
    /** 操作人编号（学生 101/102 或维修员 201/202） */
    public long actorId;
    /** 操作类型：CREATE / CLAIM / START / FINISH 等 */
    public String action;
    /** 操作成功后的工单状态：OPEN / ASSIGNED / IN_PROGRESS / DONE / CANCELLED */
    public WorkOrder.Status status;
    /** 操作说明：提交报修 / 维修员 201 / 到场检查，定位漏点 / 更换接头，试水正常 */
    public String note;
    /** 事件创建时间，由数据库默认值 CURRENT_TIMESTAMP(6) 生成 */
    public LocalDateTime createdAt;
}
