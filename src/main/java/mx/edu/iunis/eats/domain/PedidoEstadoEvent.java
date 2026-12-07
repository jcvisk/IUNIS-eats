package mx.edu.iunis.eats.domain;

public class PedidoEstadoEvent {
    private final Long pedidoId;
    private final Long usuarioId;
    private final String nuevoEstado;

    public PedidoEstadoEvent(Long pedidoId, Long usuarioId, String nuevoEstado) {
        this.pedidoId = pedidoId;
        this.usuarioId = usuarioId;
        this.nuevoEstado = nuevoEstado;
    }

    public Long getPedidoId() { return pedidoId; }
    public Long getUsuarioId() { return usuarioId; }
    public String getNuevoEstado() { return nuevoEstado; }
}