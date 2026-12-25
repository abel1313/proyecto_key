package com.ventas.key.mis.productos.entity;


import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonManagedReference;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "clientes")
@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class Cliente extends BaseId{

      @NotNull( message = "El nombre es requerido")
      @NotEmpty(message = "El nombre no deberia ir vacio")
      @Column(name = "nombre_persona")
      private String nombrePersona;

        @Column(name = "segundo_nombre")
        private String segundoNombre;

      @NotEmpty(message = "El apeido paterno no deberia ir vacio")
      @NotNull( message = "El apeido paterno es requerido")
      @Column(name = "apeido_paterno")
      private String apeidoPaterno;

      // Opcional desde mejora 15 (PLAN_MEJORAS.md) — antes era obligatorio (@NotEmpty/@NotNull).
      @Column(name = "apeido_materno")
      private String apeidoMaterno;
      @Column(name = "fecha_nacimiento")
      private LocalDate fechaNacimiento;

      private String sexo;

      @NotBlank(message = "El correo electronico es requerido")
      @Email(message = "El correo electronico debe tener un formato valido")
      @Column(name = "correo_electronico")
      private String correoElectronico;

      @NotBlank(message = "El numero telefonico es requerido")
      @Pattern(regexp = "^\\d{10}$", message = "El numero telefonico debe tener 10 digitos")
      @Column(name = "numero_telefonico")
      private String numeroTelefonico;

      @Column(name = "correo_verificado")
      private Boolean correoVerificado = Boolean.FALSE;

      @Column(name = "codigo_verificacion")
      private String codigoVerificacion;

      @Column(name = "codigo_verificacion_expira")
      private LocalDateTime codigoVerificacionExpira;

      // Correo nuevo escrito por el cliente, esperando verificacion (mejora 15). correoElectronico
      // NO cambia hasta que se verifique este valor con el codigo enviado aqui.
      @Column(name = "correo_pendiente")
      private String correoPendiente;

      // true = nombre/apeidoPaterno/numeroTelefonico/correoElectronico ya estan llenos (mejora 15).
      // Se recalcula solo en cada guardado, ver recalcularDatosCompletos().
      @Column(name = "datos_completos")
      private Boolean datosCompletos = Boolean.FALSE;

      // Preferencia de correos no transaccionales (seguimiento de pedido, alerta de stock de
      // favoritos). El ticket de compra y los codigos de verificacion/reset NO dependen de esto.
      // Se actualiza SOLO via ClienteControllerImpl PUT /{id}/preferencias-correo -- el guardado
      // generico (save/update) preserva siempre el valor existente (mismo criterio que
      // codigoVerificacion/correoVerificado, ver el comentario en ClienteControllerImpl.save()).
      @Column(name = "recibir_correos", nullable = false)
      private Boolean recibirCorreos = Boolean.TRUE;

      // Checkbox independiente de recibirCorreos (2026-09-03) -- correos de promociones. Se
      // actualiza SOLO via ClienteControllerImpl PUT /{id}/preferencias-promociones, mismo
      // criterio que recibirCorreos: el guardado generico preserva siempre el valor existente.
      @Column(name = "recibir_promociones", nullable = false)
      private Boolean recibirPromociones = Boolean.TRUE;

      // Baja de cliente (2026-12-25, pedido del dueño): «que no muestre clientes con el nombre de
      // personas que a la mejor ya murieron». La baja NO borra nada: la fila, sus ventas, pedidos,
      // rifas y reportes se quedan. Mientras activo=false los getters de nombre regresan
      // NOMBRE_DADO_DE_BAJA (y apellidos vacíos), así que todo lo que arma el nombre desde la
      // entidad (JSON de ventas/pedidos/rifas, tickets, reportes, correos) ya no lo muestra.
      // El nombre real sigue en la base; se lee con los getters *Real() (sin JSON).
      // Se cambia SOLO por PUT /v1/clientes/{id}/baja y /{id}/reactivar.
      public static final String NOMBRE_DADO_DE_BAJA = "Cliente dado de baja";

      @Column(name = "activo", nullable = false)
      private Boolean activo = Boolean.TRUE;

      @Column(name = "fecha_baja")
      private LocalDateTime fechaBaja;

    @OneToOne
    @JoinColumn(name = "usuario_id")
    @JsonBackReference
    private Usuario usuario;

      @OneToMany(mappedBy = "cliente", cascade = CascadeType.ALL, orphanRemoval = true)
      @JsonManagedReference
      private Set<Direccion> listDirecciones;

      @JsonIgnore
      public boolean estaDadoDeBaja() {
            return Boolean.FALSE.equals(activo);
      }

      public String getNombrePersona() {
            return estaDadoDeBaja() ? NOMBRE_DADO_DE_BAJA : nombrePersona;
      }

      public String getSegundoNombre() {
            return estaDadoDeBaja() ? "" : segundoNombre;
      }

      public String getApeidoPaterno() {
            return estaDadoDeBaja() ? "" : apeidoPaterno;
      }

      public String getApeidoMaterno() {
            return estaDadoDeBaja() ? "" : apeidoMaterno;
      }

      /** Nombre guardado en la base, aunque el cliente esté dado de baja. Nunca viaja en el JSON. */
      @JsonIgnore
      public String getNombrePersonaReal() { return nombrePersona; }

      @JsonIgnore
      public String getApeidoPaternoReal() { return apeidoPaterno; }

      @JsonIgnore
      public String getApeidoMaternoReal() { return apeidoMaterno; }

      @PrePersist
      @PreUpdate
      private void recalcularDatosCompletos() {
            // Candado: si alguna pantalla manda de regreso un cliente dado de baja tal como lo
            // recibió (con el nombre oculto) y se guarda con merge (p. ej. Rifa tiene
            // cascade MERGE hacia Cliente), aquí se frena antes de pisar el nombre real.
            if (NOMBRE_DADO_DE_BAJA.equals(nombrePersona)) {
                  throw new IllegalStateException("No se puede guardar un cliente con el nombre «"
                        + NOMBRE_DADO_DE_BAJA + "»: reactívalo primero para editar sus datos.");
            }
            if (activo == null) {
                  activo = Boolean.TRUE;
            }
            this.datosCompletos = nombrePersona != null && !nombrePersona.isBlank()
                  && apeidoPaterno != null && !apeidoPaterno.isBlank()
                  && numeroTelefonico != null && !numeroTelefonico.isBlank()
                  && correoElectronico != null && !correoElectronico.isBlank();
      }

      public Cliente(
            String nombrePersona,
            String segundoNombre,
            String apeidoPaterno,
            String apeidoMaterno,
            LocalDate fechaNacimiento,
            String sexo,
            String correoElectronico,
            String numeroTelefonico,
            Set<Direccion> listDirecciones){

            this.nombrePersona = nombrePersona;
            this.segundoNombre = segundoNombre;
            this.apeidoPaterno = apeidoPaterno;
            this.apeidoMaterno = apeidoMaterno;
            this.fechaNacimiento = fechaNacimiento;
            this.sexo = sexo;
            this.correoElectronico = correoElectronico;
            this.numeroTelefonico = numeroTelefonico;
            this.listDirecciones = listDirecciones;

      }


}
