package sadnex.is.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sadnex.is.entity.Person;

import java.util.Collection;
import java.util.List;

public interface PersonRepository extends JpaRepository<Person, Long>, JpaSpecificationExecutor<Person> {
    boolean existsByPassportID(String passportID);

    boolean existsByPassportIDAndIdNot(String passportID, Long id);

    @Query("select p.passportID from Person p where p.passportID in :values")
    List<String> findPassportIDsIn(@Param("values") Collection<String> values);
}
