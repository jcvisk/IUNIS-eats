
package mx.edu.iunis.eats.repository;

import mx.edu.iunis.eats.domain.Menu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MenuRepository extends JpaRepository<Menu, Long> {

    Optional<Menu> findByIdPeriodo(Long idPeriodo);

    Optional<Menu> findByIdPeriodoAndEstadoPublicacion(
            Long idPeriodo,
            String estadoPublicacion
    );

}
