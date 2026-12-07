
package mx.edu.iunis.eats.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "historial_pedido")
public class HistorialPedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_historial")
    private Long id;

    @Column(name = "id_pedido", nullable = false)
    private Long idPedido;

    // Identificador histórico, sin relación FK con users.
    @Column(name = "id_usuario")
    private Long idUsuario;

    // Nombre conservado aunque se elimine la cuenta.
    @Column(name = "actor_nombre", nullable = false)
    private String actorNombre;

    @Column(name = "estado_anterior")
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false)
    private String estadoNuevo;

    @Column(name = "tipo_accion", nullable = false)
    private String tipoAccion;

    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;

    @Column(name = "motivo")
    private String motivo;

    // Representación de los datos antes y después.
    @Column(name = "cambios_antes", columnDefinition = "TEXT")
    private String cambiosAntes;

    @Column(name = "cambios_despues", columnDefinition = "TEXT")
    private String cambiosDespues;

    // Getters y setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getIdPedido() {
        return idPedido;
    }

    public void setIdPedido(Long idPedido) {
        this.idPedido = idPedido;
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Long idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getActorNombre() {
        return actorNombre;
    }

    public void setActorNombre(String actorNombre) {
        this.actorNombre = actorNombre;
    }

    public String getEstadoAnterior() {
        return estadoAnterior;
    }

    public void setEstadoAnterior(String estadoAnterior) {
        this.estadoAnterior = estadoAnterior;
    }

    public String getEstadoNuevo() {
        return estadoNuevo;
    }

    public void setEstadoNuevo(String estadoNuevo) {
        this.estadoNuevo = estadoNuevo;
    }

    public String getTipoAccion() {
        return tipoAccion;
    }

    public void setTipoAccion(String tipoAccion) {
        this.tipoAccion = tipoAccion;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getCambiosAntes() {
        return cambiosAntes;
    }

    public void setCambiosAntes(String cambiosAntes) {
        this.cambiosAntes = cambiosAntes;
    }

    public String getCambiosDespues() {
        return cambiosDespues;
    }

    public void setCambiosDespues(String cambiosDespues) {
        this.cambiosDespues = cambiosDespues;
    }
}
