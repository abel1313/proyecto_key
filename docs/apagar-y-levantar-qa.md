# Apagar y levantar QA en el VPS

Apagar QA libera RAM y no borra nada: solo deja los pods en 0 réplicas.

## Apagar QA

```bash
kubectl scale deploy,sts --all -n qa --replicas=0
kubectl scale deploy --all -n ingles-back-qa --replicas=0
kubectl scale deploy --all -n ingles-front-qa --replicas=0
```

## Levantar QA

Primero RabbitMQ y Redis, porque las apps pueden depender de ellos:

```bash
kubectl scale sts --all -n qa --replicas=1
kubectl scale deploy redis -n qa --replicas=1
```

Después todo lo demás:

```bash
kubectl scale deploy --all -n qa --replicas=1
kubectl scale deploy --all -n ingles-back-qa --replicas=1
kubectl scale deploy --all -n ingles-front-qa --replicas=1
```

## Revisar

```bash
kubectl get pods -A | grep qa     # al levantar: todos en Running y 1/1
free -h                           # RAM disponible
```
