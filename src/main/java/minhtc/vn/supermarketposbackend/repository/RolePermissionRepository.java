package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.entity.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {

//    @Query(value = """
//        select new  from RolePermission rp
//            join Role r on rp.role_id = r.id
//            join functions f on rp.function_id = f.id
//            join actions a on rp.action_id = a.id
//            where rp.role_id = :roleId
//    """)
    List<RolePermission> findAllByRoleId(@Param("roleId") Long roleId);

    List<RolePermission> findAllByFunctionId(Long functionId);

    boolean existsByRoleIdAndFunctionIdAndActionId(Long roleId, Long functionId, Long actionId);

    void deleteByRoleIdAndFunctionIdAndActionId(Long roleId, Long functionId, Long actionId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM RolePermission rp WHERE rp.roleId = :roleId")
    void deleteAllByRoleId(@Param("roleId") Long roleId);

}
