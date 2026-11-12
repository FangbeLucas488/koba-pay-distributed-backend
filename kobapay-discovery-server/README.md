# kobapay-discovery-server

Annuaire des services de KobaPay (Eureka Server), port **8761**. Dashboard : http://localhost:8761

- `user-wallet-service` et `transaction-management-service` s'y enregistrent au démarrage (nom, adresse, port, chemins publics `gateway-paths`) et envoient un signal de vie régulier.
- `kobapay-gateway` lit l'annuaire pour router.
- Config : `configuration/EurekaServerConfig` (`@EnableEurekaServer`) et `application.yaml`.

Réglages de développement : `enable-self-preservation: false` et éviction toutes les 5 s, pour qu'un service arrêté disparaisse vite. En production, remettre la protection par défaut, sécuriser le dashboard et répliquer l'annuaire.

```bash
./mvnw -f kobapay-discovery-server/pom.xml clean package -DskipTests
docker compose up -d --build kobapay-discovery-server
```

Hors Docker, les services s'enregistrent avec `localhost`. Dans Docker, compose positionne `EUREKA_INSTANCE_HOSTNAME` au nom du service. Mélanger les deux modes (passerelle dans Docker, services dans l'IDE) ne fonctionne pas : la passerelle recevrait `localhost` comme adresse des services.
