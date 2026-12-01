# ADR-012 – Package structure: `business` (boundary / control / entity) and `integration`

- **Status:** Accepted (structure given by the user, 2026-12-01; placement of channel/source adapters and the repository port proposed by the AI)
- **Related:** ADR-001, ADR-008, ADR-010, `03-architecture.md` §3

## Context

Slice 1 used one package per feature (`event/`, `delivery/`, `admin/`), with MongoDB annotations on the domain classes and Mongo queries next to them. The user asked for a different structure in every application: all business logic under `business`, split into boundary, control and entity, and everything technical (MongoDB now; security and RabbitMQ later) under `integration`.

## Decision

```
com.sonrisa.<service>/
  business/<component>/          one component per business area (event, rule, delivery, channel, …)
    boundary/                    REST controllers + request/response DTOs
    control/                     services (use cases) + ports (interfaces such as EventRepository)
    entity/                      domain classes, enums, filters – plain Kotlin, no Spring/Mongo annotations
  integration/
    mongodb/<component>/         *Document (@Document, indexes), Mongo*Repository implementing the port, query mapping
    rabbitmq/                    later: topology, publisher, consumer (ADR-010)
    security/                    later: Spring Security config, admin seeding (ADR-005)
```

1. **Dependency direction:** `integration` → `business`, never the other way. `business` may use Spring stereotypes (`@Service`, `@RestController`) and `commons/web`, but not Spring Data, the Mongo driver or Spring AMQP.
2. **Ports in `control`:** a control that needs persistence or messaging declares an interface (e.g. `EventRepository`); `integration` implements it (`MongoEventRepository`). The Spring context wires the implementation.
3. **Separate Mongo documents:** entities have no persistence annotations. `EventDocument` / `DeliveryDocument` carry `@Document` and the unique indexes (AC-15.1, AC-21.1) and map to and from the entity.
4. **Response DTOs live in `boundary`** next to the controller, so the API shape can change without touching entities.
5. **Proposed by the AI, open to review:**
   - Channel contract (`ChannelAdapter`, `ChannelRegistry`) → `business/channel/control`, `OutboundMessage` / `DeliveryResult` → `business/channel/entity`. The concrete adapters (email, Slack, console) talk to external systems, so they go to `integration/channel/<type>`. "One class + one config entry" (ADR-008) still holds.
   - Same for sources: `SourceAdapter` → `business/source/control`, `usgs/`, `gdacs/`, `rss/`, `market/`, `simulator/` → `integration/source/<type>`.
   - Tests follow the main package of the class under test (`MongoEventRepositoryComponentTest` in `integration.mongodb.event`).

## Alternatives considered

| Option | Why not |
|---|---|
| Keep package-by-feature (slice 1) | User decision |
| Keep `@Document` on the entity (common BCE shortcut) | Puts MongoDB-specific code into `business`, against the user's request; costs one mapping class per collection |
| `business` depends on the Mongo repository class directly (no port) | Business would import `integration`; no way to check the direction with ArchUnit |
| Separate Gradle modules per layer | Overkill for two small services; packages + ArchUnit are enough |

## Consequences

- ➕ MongoDB, RabbitMQ and security can be replaced or mocked without touching business code. The move to Temporal (ADR-011) stays in `integration`.
- ➕ The rules are checkable: ArchUnit asserts `business..` doesn't depend on `integration..`, `org.springframework.data..` or `org.springframework.amqp..` (to add with the ArchUnit slice).
- ➖ One extra document class + mapping per collection, and one port interface per repository.
- ➖ Field names in Mongo queries (`"occurredAt"`) must match `*Document`, not the entity; a rename needs both.
