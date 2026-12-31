package com.tick.identity.internal.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tick.identity.api.AccountDirectory.DisplayAccount;
import com.tick.identity.api.AccountDirectory.MemberProfile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

@Mapper
public interface AccountMapper extends BaseMapper<Account> {
    @Select("""
            <script>
            SELECT id, username, avatar FROM db_account WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<DisplayAccount> displayAccounts(@Param("ids") Collection<Integer> ids);

    @Select("SELECT username, email, bio, avatar FROM db_account WHERE id = #{id}")
    MemberProfile memberProfile(Integer id);

    @Select("SELECT role FROM db_account WHERE id = #{id}")
    String role(Integer id);
}
