package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.hexagonal.dominio.port.out.ImagenPort;
import com.ventas.key.mis.productos.repository.IImagenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/**
 * Borra imagenes que ya no usa nadie: la fila aqui y el archivo (con su miniatura) en el micro de imagenes.
 *
 * <p>Al micro se le mandan los NOMBRES de archivo, no los ids. Las dos aplicaciones comparten la tabla: si se borra la fila aqui
 * y se manda el id, cuando el aviso llega el micro ya no tiene de donde sacar que archivo era y se queda en disco.
 *
 * <p>El aviso sale despues del commit: si la transaccion se deshace, la foto sigue en uso y su archivo no se debe tocar.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EliminadorDeImagenesHuerfanas {

    private final IImagenRepository iImagenRepository;
    private final ImagenPort imagenPort;

    @Transactional
    public void eliminar(List<Long> imagenIds) {
        if (imagenIds.isEmpty()) return;
        List<String> nombresDeArchivo = iImagenRepository.findNombresDeArchivoByIdIn(imagenIds);
        iImagenRepository.deleteByIdIn(imagenIds);
        avisarDespuesDelCommit(nombresDeArchivo);
    }

    /**
     * Quita la foto de su producto y la borra. Usa deleteById (no el borrado en lote) porque ese es el que arrastra la relacion
     * con el producto. Si un articulo la sigue usando, la base lo rechaza y el archivo no se toca.
     */
    @Transactional
    public void eliminarConSuRelacionDeProducto(Long imagenId) {
        List<String> nombresDeArchivo = iImagenRepository.findNombresDeArchivoByIdIn(List.of(imagenId));
        iImagenRepository.deleteById(imagenId);
        avisarDespuesDelCommit(nombresDeArchivo);
    }

    private void avisarDespuesDelCommit(List<String> nombresDeArchivo) {
        if (nombresDeArchivo.isEmpty()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                avisarAlMicro(nombresDeArchivo);
            }
        });
    }

    private void avisarAlMicro(List<String> nombresDeArchivo) {
        try {
            imagenPort.deleteInagenesDisco(nombresDeArchivo);
        } catch (Exception e) {
            // La baja ya quedo confirmada: no se tumba por esto. El archivo lo recoge la limpieza de disco.
            log.warn("No se pudo avisar al micro para borrar los archivos {}: {}", nombresDeArchivo, e.getMessage());
        }
    }
}
