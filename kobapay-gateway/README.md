# kobapay-gateway

Point d'entrée unique de KobaPay (Spring Cloud Gateway, variante WebFlux/Netty, release train 2025.1.2 pour Spring Boot 4.1).
Le front, Bruno et les futurs clients appellent **`http://localhost:8000`** au lieu des services.

## Routage

Les chemins sont transmis **sans réécriture** : un service reçoit exactement l'URL appelée.

| Chemin public | Service | Destination (local / Docker) |
|---|---|---|
| `/api/v1/auth/**`, `/api/v1/users/**`, `/api/v1/wallets/**` | user-wallet-service | `localhost:8080` / `user-wallet-service:8080` |
| `/api/v1/transactions/**`, `/api/v1/transfers/**` | transaction-management-service | `localhost:8081` / `transaction-management-service:8081` |

Les routes sont dans `src/main/resources/application.yaml` (`spring.cloud.gateway.server.webflux.routes`). Ajouter un service = ajouter un bloc `id / uri / predicates`.

## Ce que fait la passerelle

| Rôle | Détail |
|---|---|
| **Contrôle du jeton** | signature (clés Keycloak téléchargées à la demande), `iss`, expiration. Sinon `401` JSON |
| **Routes publiques** | `POST /api/v1/auth/{register,login,refresh,logout}` : aucun jeton requis, un jeton périmé envoyé par le client est ignoré |
| **Routes interdites** | `/api/v1/wallets/*/credit` et `/debit` (service-à-service) : toujours `403`, et tout chemin non déclaré est refusé |
| **CORS** | géré ici une seule fois (`CORS_ALLOWED_ORIGINS`), les en-têtes CORS en double des services sont supprimés |
| **`X-Request-Id`** | généré (ou repris s'il est inoffensif), transmis au service, renvoyé au client, et une ligne de log par requête |
| **Timeouts** | connexion 3 s, réponse 30 s |

**Ce qu'elle ne fait pas** : rôles, scopes et propriété des ressources restent vérifiés par chaque service (le jeton y est transmis tel quel, et chaque service contrôle aussi son audience). La passerelle est une première barrière, pas la seule.

## Lancer

```bash
./mvnw -f kobapay-gateway/pom.xml clean package -DskipTests
docker compose up -d --build kobapay-gateway     # ou depuis l'IDE : KobaPayGatewayApplication
curl http://localhost:8000/actuator/health
```

Variables : `KEYCLOAK_PUBLIC_URL`, `KEYCLOAK_BASE_URL`, `KEYCLOAK_REALM`, `USER_WALLET_URI`, `TRANSACTION_URI`, `CORS_ALLOWED_ORIGINS`, `GATEWAY_PORT` (port publié par compose).

## Vérifier

```bash
curl -i http://localhost:8000/api/v1/users                      # 401 sans jeton
curl -i -X POST http://localhost:8000/api/v1/auth/login -H 'Content-Type: application/json' \
     -d '{"identifier":"0100000000","password":"..."}'          # 200 : réponse du service
curl -i -X POST http://localhost:8000/api/v1/wallets/1/credit \
     -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{}'   # 403, même avec un jeton valide
```

## Limites et suite

- **Les ports 8080 et 8081 restent publiés** dans `docker-compose.yaml` pour le développement : on peut donc contourner la passerelle. En production, ne publier que le port 8000.
- Pas de limitation de débit (le filtre `RequestRateLimiter` demande Redis) ni de circuit breaker (Resilience4j) : à ajouter si besoin.
- Les URL de Swagger restent sur chaque service (`:8080`, `:8081`) ; une agrégation via la passerelle est possible plus tard.
- Les appels de transaction-management-service vers user-wallet-service passent **directement** (service à service), pas par la passerelle.
