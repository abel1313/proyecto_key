package com.ventas.key.hexagonal.cinta.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.cinta.dominio.puerto.entrada.AdministrarFrasesDeCintaCasoUso;
import com.ventas.key.hexagonal.cinta.dominio.puerto.entrada.ConsultarCintaVisibleCasoUso;
import com.ventas.key.hexagonal.cinta.infraestructura.entrada.rest.dto.FraseVisibleResponse;
import com.ventas.key.hexagonal.cinta.infraestructura.entrada.rest.dto.PromocionParaLigarResponse;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * [Hexagonal: Driving Adapter] La cinta que ve el cliente y las promociones que se pueden ligar a una frase. El alta, cambio y baja de frases
 * siguen en {@code CintaPromocionController} (CRUD genérico de siempre, misma ruta {@code /v1/cinta}).
 */
@RestController
@RequestMapping("/v1/cinta")
@RequiredArgsConstructor
@Slf4j
public class CintaVisibleController {

    private final ConsultarCintaVisibleCasoUso cintaVisible;
    private final AdministrarFrasesDeCintaCasoUso administrarFrases;

    /**
     * Público (ver SecurityConfig). Si algo falla responde la lista vacía con 200: la cinta es un adorno y jamás debe ensuciarle la pantalla
     * al cliente.
     */
    @GetMapping("/activos")
    public ResponseEntity<ResponseGeneric<List<FraseVisibleResponse>>> activos() {
        try {
            return ResponseEntity.ok(new ResponseGeneric<List<FraseVisibleResponse>>(cintaVisible.visibles().stream().map(FraseVisibleResponse::de).toList()));
        } catch (RuntimeException e) {
            log.error("No se pudo armar la cinta; se responde vacía", e);
            return ResponseEntity.ok(new ResponseGeneric<List<FraseVisibleResponse>>(List.<FraseVisibleResponse>of()));
        }
    }

    /** Solo quien administra la cinta (regla GET /v1/cinta/** de SecurityConfig): campañas y descuentos con su nombre interno. */
    @GetMapping("/promociones-para-ligar")
    public ResponseEntity<ResponseGeneric<List<PromocionParaLigarResponse>>> promocionesParaLigar() {
        return ResponseEntity.ok(new ResponseGeneric<List<PromocionParaLigarResponse>>(administrarFrases.promocionesParaLigar().stream().map(PromocionParaLigarResponse::de).toList()));
    }
}
