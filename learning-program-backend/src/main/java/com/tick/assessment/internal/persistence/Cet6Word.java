package com.tick.assessment.internal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * CET6 词表单词，对应 db_cet6。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("db_cet6")
public class Cet6Word {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private String word;
    private String translation;
}
