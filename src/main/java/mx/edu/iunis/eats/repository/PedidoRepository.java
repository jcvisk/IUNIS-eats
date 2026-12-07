
package mx.edu.iunis.eats.repository;

import mx.edu.iunis.eats.domain.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    List<Pedido> findByEstadoOrderByFechaHoraAsc(String estado);

    List<Pedido> findAllByOrderByFechaHoraDesc();

    long countByEstado(String estado);

    List<Pedido> findByIdUsuarioOrderByFechaHoraDesc(Long idUsuario);

    // Bloquea el pedido durante una transacción.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pedido p WHERE p.id = :id")
    Optional<Pedido> buscarPorIdConBloqueo(@Param("id") Long id);
}
