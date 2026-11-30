
package mx.edu.iunis.eats.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "periodo_servicio")
public class PeriodoServicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_periodo")
    private Long id;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Column(name = "tipo_servicio", nullable = false)
    private String tipoServicio;

    @Column(name = "limite_hora", nullable = false)
    private LocalTime limiteHora;

    @Column(name = "estado_periodo", nullable = false)
    private String estadoPeriodo;

    public PeriodoServicio() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public String getTipoServicio() {
        return tipoServicio;
    }

    public void setTipoServicio(String tipoServicio) {
        this.tipoServicio = tipoServicio;
    }

    public LocalTime getLimiteHora() {
        return limiteHora;
    }

    public void setLimiteHora(LocalTime limiteHora) {
        this.limiteHora = limiteHora;
    }

    public String getEstadoPeriodo() {
        return estadoPeriodo;
    }

    public void setEstadoPeriodo(String estadoPeriodo) {
        this.estadoPeriodo = estadoPeriodo;
    }
}
