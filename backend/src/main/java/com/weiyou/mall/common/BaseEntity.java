package com.weiyou.mall.common;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.util.Date;

/**
 * 实体公共字段，MyBatis-Plus 自动填充审计时间并处理逻辑删除。
 *
 * 对应表须有 create_time / update_time / is_deleted 三列，is_deleted 为 0 未删、1 已删。
 */
@Data
public abstract class BaseEntity {

    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    @TableLogic
    private Integer isDeleted;
}
