
package mx.edu.iunis.eats.dto;

import java.math.BigDecimal;

public class ComboMenuDTO {

    private Long id;
    private String nombre;
    private String descripcion;
    private String imagen;
    private BigDecimal precio;
    private Boolean disponibilidad;

    public ComboMenuDTO(
            Long id,
            String nombre,
            String descripcion,
            String imagen,
            BigDecimal precio,
            Boolean disponibilidad
    ) {
        this.id = id;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.imagen = imagen;
        this.precio = precio;
        this.disponibilidad = disponibilidad;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public String getImagen() { return imagen; }
    public BigDecimal getPrecio() { return precio; }
    public Boolean getDisponibilidad() { return disponibilidad; }
}
