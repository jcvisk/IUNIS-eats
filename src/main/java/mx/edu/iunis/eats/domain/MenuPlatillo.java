package mx.edu.iunis.eats.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "menu_platillo")
@IdClass(MenuPlatilloId.class)
public class MenuPlatillo {

    @Id
    @Column(name = "id_menu")
    private Long idMenu;

    @Id
    @Column(name = "id_platillo")
    private Long idPlatillo;

    @Column(name = "precio_publicado", nullable = false)
    private BigDecimal precioPublicado;

    @Column(name = "disponibilidad", nullable = false)
    private Boolean disponibilidad;

    public MenuPlatillo() {
    }

    public Long getIdMenu() {
        return idMenu;
    }

    public void setIdMenu(Long idMenu) {
        this.idMenu = idMenu;
    }

    public Long getIdPlatillo() {
        return idPlatillo;
    }

    public void setIdPlatillo(Long idPlatillo) {
        this.idPlatillo = idPlatillo;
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