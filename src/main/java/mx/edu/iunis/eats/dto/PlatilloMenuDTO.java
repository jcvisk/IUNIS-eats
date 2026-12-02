
package mx.edu.iunis.eats.dto;

import java.math.BigDecimal;

public class PlatilloMenuDTO {

    private Long id;
    private String nombre;
    private String descripcion;
    private String imagen;
    private String categoria;
    private BigDecimal precio;
    private Boolean disponibilidad;

    public PlatilloMenuDTO(
            Long id,
            String nombre,
            String descripcion,
            String imagen,
            String categoria,
            BigDecimal precio,
            Boolean disponibilidad
    ) {
        this.id = id;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.imagen = imagen;
        this.categoria = categoria;
        this.precio = precio;
        this.disponibilidad = disponibilidad;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public String getImagen() { return imagen; }
    public String getCategoria() { return categoria; }
    public BigDecimal getPrecio() { return precio; }
    public Boolean getDisponibilidad() { return disponibilidad; }
}
