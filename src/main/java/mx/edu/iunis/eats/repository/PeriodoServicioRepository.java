
package mx.edu.iunis.eats.repository;

import mx.edu.iunis.eats.domain.PeriodoServicio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PeriodoServicioRepository extends JpaRepository<PeriodoServicio, Long> {

    // Obtener todos los periodos de una fecha.
    List<PeriodoServicio> findByFechaOrderByLimiteHoraAsc(LocalDate fecha);

    // Buscar un periodo por fecha y hora límite.
    Optional<PeriodoServicio> findByFechaAndLimiteHora(
            LocalDate fecha,
            LocalTime limiteHora
    );

    // Buscar un periodo por fecha y tipo de servicio.
    Optional<PeriodoServicio> findByFechaAndTipoServicio(
            LocalDate fecha,
            String tipoServicio
    );

    // Obtener todos los periodos de una fecha y tipo de servicio.
    List<PeriodoServicio> findByFechaAndTipoServicioOrderByLimiteHoraAsc(
            LocalDate fecha,
            String tipoServicio
    );
}
