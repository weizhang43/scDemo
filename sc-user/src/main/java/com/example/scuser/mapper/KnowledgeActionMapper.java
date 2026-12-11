package com.example.scuser.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.curry.model.KnowledgeAction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Mapper
public interface KnowledgeActionMapper extends BaseMapper<KnowledgeAction> {

    /** 耗时 TOP10：按 knowledge_id 汇总 view 行为的 duration（仅统计 duration >= 5 的有效刷题） */
    @Select("select knowledge_id as kid, sum(duration) as sec " +
            "from t_knowledge_action " +
            "where action = 'view' and duration >= 5 " +
            "group by knowledge_id " +
            "having sum(duration) > 0 " +
            "order by sec desc " +
            "limit 10")
    List<Map<String, Object>> topDurationByKnowledge();

    /** 单日耗时 TOP10：按天汇总 view 行为的 duration（仅统计 duration >= 5 的有效刷题） */
    @Select("select DATE(create_time) as day, sum(duration) as sec " +
            "from t_knowledge_action " +
            "where action = 'view' and duration >= 5 " +
            "group by DATE(create_time) " +
            "having sum(duration) > 0 " +
            "order by sec desc " +
            "limit 10")
    List<Map<String, Object>> topDurationByDay();

    /** 查看次数 TOP10：按 knowledge_id 统计有效刷题次数（action='view' 且 duration >= 5） */
    @Select("select knowledge_id as kid, count(*) as cnt " +
            "from t_knowledge_action " +
            "where action = 'view' and duration >= 5 " +
            "group by knowledge_id " +
            "order by cnt desc " +
            "limit 10")
    List<Map<String, Object>> topViewCountByKnowledge();

    /** 某日刷题耗时：按 knowledge_id 汇总 view 行为的 duration（仅统计 duration >= 5 的有效刷题） */
    @Select("select knowledge_id as kid, sum(duration) as sec " +
            "from t_knowledge_action " +
            "where action = 'view' and duration >= 5 and create_time >= #{start} and create_time < #{end} " +
            "group by knowledge_id " +
            "having sum(duration) > 0 " +
            "order by sec desc")
    List<Map<String, Object>> durationByKnowledgeInRange(@Param("start") Date start, @Param("end") Date end);
}
