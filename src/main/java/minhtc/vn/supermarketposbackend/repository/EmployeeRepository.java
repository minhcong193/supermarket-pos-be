package minhtc.vn.supermarketposbackend.repository;

import minhtc.vn.supermarketposbackend.dto.response.PermissionDto;
import minhtc.vn.supermarketposbackend.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByUsername(String username);

    boolean existsByUsername(String username);

    List<Employee> findAllByRoleId(Long roleId);

    List<Employee> findAllByStatus(String status);

    @Query(value = (
            """
        select CONCAT(f.code, '.', a.code) from Employee e
            join Role r on e.roleId = r.id
            join RolePermission rp on r.id = rp.roleId
            join Function f on rp.functionId = f.id
            join Action a on rp.actionId = a.id
            where e.username = :username
    """))
    List<String> getPermission(String username);
}
