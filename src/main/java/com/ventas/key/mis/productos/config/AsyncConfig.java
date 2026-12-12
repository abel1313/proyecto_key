package com.ventas.key.mis.productos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

// Pool acotado para la carga rapida de imagenes (CargaImagenesServiceImpl.subirImagenAsync).
// @EnableAsync ya esta activo en MisProductosApplication; sin un Executor propio, Spring usa
// SimpleAsyncTaskExecutor por default, que abre un hilo nuevo SIN LIMITE por cada @Async — si
// el admin sube 50-100 fotos seguidas eso satura el servidor y bombardea al microservicio de
// imagenes con esa misma cantidad de requests simultaneos. Este bean limita cuantas subidas
// corren en paralelo; el resto se encola (hasta queueCapacity) en vez de disparar mas hilos.
@Configuration
public class AsyncConfig {

    @Bean("cargaImagenesExecutor")
    public Executor cargaImagenesExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(3);
        executor.setMaxPoolSize(6);
        executor.setQueueCapacity(300);
        executor.setThreadNamePrefix("carga-imagenes-");
        // Si el pool y la cola de 300 se llenan (burst extremo), procesa en el hilo que
        // llamo en vez de tirar RejectedExecutionException — se vuelve sincrono para ese
        // caso limite pero no se pierde ninguna imagen.
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        // El SecurityContext (y con el, el JWT que WebClientConfig propaga como Authorization
        // al microservicio de imagenes) es un ThreadLocal del hilo del request: los hilos de
        // este pool NO lo heredan solos, y sin el la subida llega sin token al micro y este
        // responde 403. Este wrapper captura el contexto al encolar la tarea (en el hilo del
        // request, donde si existe) y lo instala en el hilo del pool mientras corre.
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    // Un solo hilo a proposito (PromocionServiceImpl.enviarCorreoPromocionAsync): el envio de
    // correos de promociones es EN LOTES DE 10 con una pausa entre lotes (evitar que el SMTP de
    // OVH marque la cuenta como spam por rafaga), no en paralelo -- correPoolSize=1 obliga a que
    // los envios queden en fila si el admin dispara mas de una promocion casi al mismo tiempo, en
    // vez de mandarlas todas a la vez.
    @Bean("correoMasivoExecutor")
    public Executor correoMasivoExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("correo-masivo-");
        executor.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    // Reportes generados en segundo plano (reporte por categoria, 2026-11-10): armar el Excel/PDF lee mucho y no debe frenar a nadie.
    // Dos a la vez y una cola corta; si se llena, la peticion se rechaza con un mensaje claro (el controlador lo avisa).
    @Bean("reportesExecutor")
    public Executor reportesExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(10);
        executor.setThreadNamePrefix("reportes-");
        executor.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    // Codigos de verificacion de correo (H-10, QA 2026-12-12): se mandan fuera de la peticion para que
    // la respuesta tarde igual exista o no la cuenta (si no, el tiempo delata cuales existen). Pool chico:
    // el limite por IP y por usuario ya frena la rafaga; si la cola se llena se descarta y queda en el log.
    @Bean("correoCodigosExecutor")
    public Executor correoCodigosExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("correo-codigos-");
        executor.initialize();
        return executor;
    }
}
