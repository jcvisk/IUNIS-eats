
package mx.edu.iunis.eats.repository;

import mx.edu.iunis.eats.domain.HistorialPedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HistorialPedidoRepository
        extends JpaRepository<HistorialPedido, Long> {

    // Consultar el historial de un pedido, del más reciente al más antiguo.
    List<HistorialPedido> findByIdPedidoOrderByFechaHoraDesc(Long idPedido);
}
