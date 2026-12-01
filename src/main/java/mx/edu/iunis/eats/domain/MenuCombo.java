package mx.edu.iunis.eats.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "menu_combo")
@IdClass(MenuComboId.class)
public class MenuCombo {

    @Id
    @Column(name = "id_menu")
    private Long idMenu;

    @Id
    @Column(name = "id_combo")
    private Long idCombo;

    @Column(name = "precio_publicado", nullable = false)
    private BigDecimal precioPublicado;

    @Column(name = "disponibilidad", nullable = false)
    private Boolean disponibilidad;

    public MenuCombo() {
    }

    public Long getIdMenu() {
        return idMenu;
    }

    public void setIdMenu(Long idMenu) {
        this.idMenu = idMenu;
    }

    public Long getIdCombo() {
        return idCombo;
    }

    public void setIdCombo(Long idCombo) {
        this.idCombo = idCombo;
    }

    public BigDecimal getPrecioPublicado() {
        return precioPublicado;
    }

    public void setPrecioPublicado(BigDecimal precioPublicado) {
        this.precioPublicado = precioPublicado;
    }

    public Boolean getDisponibilidad() {
        return disponibilidad;
    }

    public void setDisponibilidad(Boolean disponibilidad) {
        this.disponibilidad = disponibilidad;
    }
}