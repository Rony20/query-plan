# Query Plan Caching System - Design Document

## Table of Contents
1. [Overview](#overview)
2. [Caching Strategy](#caching-strategy)
3. [Query Normalization](#query-normalization)
4. [Query Plan Reuse Logic](#query-plan-reuse-logic)
5. [Cache Management](#cache-management)
6. [Performance Characteristics](#performance-characteristics)
7. [Schema Evolution Handling](#schema-evolution-handling)
8. [Monitoring and Metrics](#monitoring-and-metrics)

---

## Overview

The Query Plan Caching System is a high-performance HTTP service designed to optimize SQL query execution by caching normalized query plans. The system normalizes incoming SQL queries, extracts parameters, and caches execution plans to avoid redundant parsing and planning operations.

### Key Features
- **Semantic Query Normalization**: Converts syntactically different but semantically equivalent queries to identical normalized forms
- **LRU Cache Eviction**: Maintains bounded memory usage with Least Recently Used eviction policy
- **Thread-Safe Operations**: Concurrent access support using ReadWriteLock
- **Schema Versioning**: Automatic invalidation of stale cache entries on schema changes
- **Performance Monitoring**: Real-time metrics tracking for cache efficiency and query processing times

### Architecture Components

```
┌─────────────────────────────────────────────────────────────────┐
│                        HTTP Server (Netty)                       │
│                         Port: 8090                               │
└────────────────────────────┬────────────────────────────────────┘
                             │
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                      QueryService Layer                          │
│  • Request Validation                                            │
│  • Timing Measurements                                           │
│  • Error Handling                                                │
└────────────────────────────┬────────────────────────────────────┘
                             │
                ┌────────────┴────────────┐
                ▼                         ▼
    ┌──────────────────────┐  ┌──────────────────────┐
    │ QueryNormalizer      │  │ QueryPlanCache       │
    │  • ANTLR Parsing     │  │  • LRU Storage       │
    │  • Normalization     │  │  • ReadWriteLock     │
    │  • Parameter Extract │  │  • Schema Versioning │
    └──────────────────────┘  └──────────────────────┘
                │                         │
                ▼                         ▼
    ┌──────────────────────┐  ┌──────────────────────┐
    │ NormalizingVisitor   │  │  CacheMetrics        │
    │  • AST Traversal     │  │  • Hit/Miss Tracking │
    │  • Semantic Sorting  │  │  • Eviction Count    │
    │  • Placeholder Gen   │  │  • Timing Statistics │
    └──────────────────────┘  └──────────────────────┘
```

---

## Caching Strategy

### 1. Cache Key Generation

The system uses **content-based hashing** to generate cache keys from normalized query strings:

```java
private long generateCacheKey(String sql) {
    UUID uuid = UUID.nameUUIDFromBytes(sql.getBytes(StandardCharsets.UTF_8));
    return uuid.getMostSignificantBits();
}
```

**Design Rationale:**
- **Deterministic**: Same normalized query always produces the same cache key
- **Fast**: UUID v3 (MD5-based) provides good distribution with minimal overhead
- **Compact**: 64-bit long keys minimize memory footprint
- **Collision-Resistant**: MD5 hash reduces collision probability to near-zero for query workloads

### 2. LRU Eviction Policy

The cache implements **Least Recently Used (LRU)** eviction using LinkedHashMap with access-order tracking:

```java
this.cache = new LinkedHashMap<>(capacity + 1, 0.75F, true) {
    @Override
    protected boolean removeEldestEntry(Map.Entry<Long, CacheEntry> eldest) {
        boolean shouldRemove = size() > maxCapacity;
        if (shouldRemove) {
            metrics.recordEviction();
        }
        return shouldRemove;
    }
};
```

**Access Order Mode (`true`):**
- **Read Access**: `get()` operations move entries to the tail (most recently used)
- **Write Access**: `put()` operations move/add entries to the tail
- **Eviction**: Removes head entries (least recently used) when capacity exceeded

**Advantages:**
- **Hot Query Protection**: Frequently accessed queries remain cached
- **Automatic Cleanup**: No manual eviction required
- **Memory Bounded**: Guarantees max capacity is never exceeded
- **Temporal Locality**: Leverages query access patterns

### 3. Cache Storage Structure

```java
Map<Long, CacheEntry> cache

CacheEntry {
    QueryPlan queryPlan;
    long schemaVersion;  // For schema evolution tracking
}

QueryPlan {
    String planId;           // Unique identifier (UUID)
    String normalizedQuery;  // Normalized SQL string
}
```

**Design Decisions:**
- **Long Keys**: Hash-based keys enable O(1) lookups
- **Schema Versioning**: Each entry tagged with schema version for invalidation
- **Immutable Plans**: QueryPlan objects are immutable for thread safety
- **Metadata Separation**: Metrics tracked separately to avoid lock contention

### 4. Default Configuration

| Parameter | Default Value | Rationale |
|-----------|---------------|-----------|
| Cache Capacity | 1000 entries | Balances memory usage (~1-5MB) with hit rate for typical workloads |
| Server Port | 8090 | Non-privileged port for production deployment |
| Load Factor | 0.75 | LinkedHashMap default, triggers rehash at 75% capacity |

---

## Query Normalization

### 1. Normalization Goals

Query normalization transforms syntactically different queries into a **canonical form** to maximize cache hit rates:

**Example:**
```sql
-- Input Query 1
SELECT name, id FROM users WHERE age > 25 AND status = 'active'

-- Input Query 2
SELECT id, name FROM users WHERE status = 'active' AND age > 25

-- Normalized Output (Same for both)
SELECT id, name FROM users WHERE age > ? AND status = ?
```

### 2. Normalization Process

#### Step 1: ANTLR Parsing
```
SQL String → Lexer → Tokens → Parser → Parse Tree (AST)
```

Grammar Definition (`SimpleSQL.g4`):
```antlr
selectStatement
    : SELECT selectList FROM tableName whereClause?
    ;

whereClause
    : WHERE condition
    ;

condition
    : predicate (andOr predicate)*
    ;
```

#### Step 2: AST Traversal (Visitor Pattern)

The `NormalizingVisitor` applies transformations:

```java
@Override
public String visitSelectStatement(SelectStatementContext ctx) {
    StringBuilder sb = new StringBuilder();
    sb.append("SELECT ");
    sb.append(visit(ctx.selectList()));  // Column normalization
    sb.append(" FROM ");
    sb.append(visit(ctx.tableName()));   // Table name normalization

    if (ctx.whereClause() != null) {
        sb.append(" ");
        sb.append(visit(ctx.whereClause()));  // Predicate normalization
    }

    return sb.toString();
}
```

#### Step 3: Semantic Transformations

##### 3a. Column List Sorting
```java
@Override
public String visitSelectList(SelectListContext ctx) {
    if (ctx.STAR() != null) {
        return "*";
    }

    List<String> columns = new ArrayList<>();
    for (ColumnNameContext col : ctx.columnName()) {
        columns.add(visit(col));
    }
    Collections.sort(columns);  // Alphabetical ordering
    return String.join(", ", columns);
}
```

**Before:** `SELECT name, id, email`
**After:** `SELECT email, id, name`

##### 3b. Predicate Sorting (AND Clauses Only)
```java
@Override
public String visitCondition(ConditionContext ctx) {
    List<String> predicates = collectPredicates(ctx);
    List<String> operators = collectOperators(ctx);

    // Sort only if all operators are AND (commutative)
    boolean allAnd = operators.stream().allMatch(op -> op.equals("AND"));
    if (allAnd && predicates.size() > 1) {
        Collections.sort(predicates);  // Lexicographical ordering
    }

    return reconstructCondition(predicates, operators);
}
```

**Before:** `WHERE age > 25 AND status = 'active' AND id = 123`
**After:** `WHERE age > ? AND id = ? AND status = ?`

**Why OR is not sorted:** OR operations are not commutative in terms of short-circuit evaluation semantics.

##### 3c. Identifier Normalization
```java
@Override
public String visitTableName(TableNameContext ctx) {
    return ctx.IDENTIFIER().getText().toLowerCase();
}

@Override
public String visitColumnName(ColumnNameContext ctx) {
    return ctx.IDENTIFIER().getText().toLowerCase();
}
```

**Before:** `SELECT Name FROM Users`
**After:** `SELECT name FROM users`

### 3. Parameter Extraction

Values are replaced with placeholders (`?`) and extracted into `ParameterBinding` objects:

```java
@Override
public String visitValue(ValueContext ctx) {
    if (ctx.NULL() != null) {
        extractedParameters.add(new ParameterBinding(
            parameterPosition++,
            "NULL",
            ParameterType.NULL
        ));
        return "NULL";
    }

    if (ctx.NUMBER() != null) {
        String numberText = ctx.NUMBER().getText();
        if (numberText.contains(".")) {
            extractedParameters.add(new ParameterBinding(
                parameterPosition++,
                Double.parseDouble(numberText),
                ParameterType.NUMBER
            ));
        } else {
            extractedParameters.add(new ParameterBinding(
                parameterPosition++,
                Long.parseLong(numberText),
                ParameterType.NUMBER
            ));
        }
    } else if (ctx.STRING() != null) {
        String stringValue = ctx.STRING().getText();
        stringValue = stringValue.substring(1, stringValue.length() - 1);  // Remove quotes
        stringValue = stringValue.replace("''", "'");  // Unescape quotes
        extractedParameters.add(new ParameterBinding(
            parameterPosition++,
            stringValue,
            ParameterType.STRING
        ));
    }

    return "?";
}
```

**ParameterBinding Structure:**
```java
class ParameterBinding {
    int position;           // 0-based index
    Object value;          // Actual value (Integer, String, null)
    ParameterType type;    // NUMBER, STRING, NULL
}
```

**Example:**
```sql
-- Input
SELECT * FROM orders WHERE customer_id = 'C123' AND total > 99.99

-- Normalized Query
SELECT * FROM orders WHERE customer_id = ? AND total = ?

-- Extracted Parameters
[
  {position: 0, value: "C123", type: STRING},
  {position: 1, value: 99.99, type: NUMBER}
]
```

### 4. Normalization Result

```java
class NormalizationResult {
    String normalizedQuery;          // "SELECT id FROM users WHERE age > ?"
    List<ParameterBinding> parameters;  // [{position: 0, value: 25, type: NUMBER}]
    long cacheKey;                   // Generated hash
}
```

---

## Query Plan Reuse Logic

### 1. Query Execution Flow

```
HTTP Request (SQL)
       │
       ▼
┌──────────────────┐
│ Validation       │ ──── Null/Empty Check
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ Normalization    │ ──── Parse + Extract Parameters
│  (Timed)         │
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│ Cache Lookup     │ ──── cacheKey = hash(normalizedQuery)
│  (ReadLock)      │
└────────┬─────────┘
         │
    ┌────┴────┐
    │         │
  HIT       MISS
    │         │
    ▼         ▼
┌───────┐  ┌──────────────────┐
│Return │  │ Generate Plan    │ ──── Create UUID, Build QueryPlan
│ Cached│  │  (Timed + Delay) │
│ Plan  │  └────────┬─────────┘
└───────┘           │
                    ▼
              ┌──────────────────┐
              │ Store in Cache   │ ──── put(cacheKey, plan)
              │  (WriteLock)     │
              └────────┬─────────┘
                       │
                       ▼
                 ┌──────────┐
                 │  Return  │
                 │ New Plan │
                 └──────────┘
```

### 2. Cache Lookup Implementation

```java
public Optional<QueryPlan> get(long cacheKey) {
    readWriteLock.readLock().lock();
    try {
        CacheEntry cacheEntry = cache.get(cacheKey);
        if (cacheEntry != null) {
            // Schema version check for automatic invalidation
            if (cacheEntry.getSchemaVersion() < schemaVersion) {
                metrics.recordCacheMiss();
                return Optional.empty();
            }

            metrics.recordCacheHit();
            return Optional.of(cacheEntry.getQueryPlan());
        }

        metrics.recordCacheMiss();
        return Optional.empty();

    } finally {
        readWriteLock.readLock().unlock();
    }
}
```

**Key Features:**
- **Read Lock**: Allows concurrent reads for high throughput
- **Schema Validation**: Stale entries treated as misses
- **Metrics Integration**: Every access recorded for monitoring
- **Optional Pattern**: Clean null handling

### 3. Cache Update Implementation

```java
public void put(long cacheKey, QueryPlan newQueryPlan) {
    readWriteLock.writeLock().lock();
    try {
        cache.put(cacheKey, new CacheEntry(newQueryPlan, schemaVersion));
        metrics.updateCacheSize(cache.size());
    } finally {
        readWriteLock.writeLock().unlock();
    }
}
```

**Key Features:**
- **Write Lock**: Exclusive access during modification
- **Schema Tagging**: New entries tagged with current schema version
- **Automatic Eviction**: LinkedHashMap handles LRU cleanup
- **Size Tracking**: Metrics updated atomically

### 4. QueryService Integration

```java
public SigQueryResult execute(String sql) {
    if (sql == null) {
        return new SigQueryResult(null, null, false, false, "Sql query required");
    }

    try {
        // Phase 1: Normalization (Timed)
        long startTime = System.nanoTime();
        NormalizationResult normalize = QueryNormalizer.normalize(sql);
        long endTime = System.nanoTime();
        queryPlanCache.getMetrics().recordNormalizationTime(endTime - startTime);

        long cacheKey = normalize.getCacheKey();

        // Phase 2: Cache Lookup
        Optional<QueryPlan> queryPlanOptional = queryPlanCache.get(cacheKey);

        if (queryPlanOptional.isPresent()) {
            // Cache HIT - Return existing plan
            return new SigQueryResult(
                queryPlanOptional.get(),
                normalize,
                true,   // cacheHit = true
                true,   // success = true
                null
            );
        }

        // Phase 3: Plan Generation (Timed + Simulated Delay)
        long delayNanos = 50_000 + random.nextInt(4_950_001);  // 50μs - 5ms
        startTime = System.nanoTime();
        while (System.nanoTime() - startTime < delayNanos) {
            // Busy wait to simulate plan generation cost
        }

        QueryPlan newQueryPlan = new QueryPlan(
            UUID.randomUUID().toString(),
            normalize.getNormalizedQuery()
        );
        endTime = System.nanoTime();
        queryPlanCache.getMetrics().recordPlanGenerationTime(endTime - startTime);

        // Phase 4: Cache Update
        queryPlanCache.put(cacheKey, newQueryPlan);

        return new SigQueryResult(
            newQueryPlan,
            normalize,
            false,  // cacheHit = false
            true,   // success = true
            null
        );

    } catch (RuntimeException e) {
        return new SigQueryResult(null, null, false, false, e.getMessage());
    }
}
```

### 5. Reuse Scenarios

#### Scenario 1: Exact Query Reuse
```sql
-- First Request
SELECT * FROM users WHERE id = 123
→ MISS → Generate Plan → Cache

-- Second Request (Same Query)
SELECT * FROM users WHERE id = 123
→ HIT → Return Cached Plan
```

#### Scenario 2: Parameterized Query Reuse
```sql
-- First Request
SELECT * FROM users WHERE id = 123
→ Normalized: "SELECT * FROM users WHERE id = ?"
→ MISS → Generate Plan → Cache

-- Second Request (Different Parameter)
SELECT * FROM users WHERE id = 456
→ Normalized: "SELECT * FROM users WHERE id = ?"
→ HIT → Return Cached Plan  ✓ (Same normalized form)
```

#### Scenario 3: Semantic Equivalence Reuse
```sql
-- First Request
SELECT name, id FROM users WHERE age > 25 AND status = 'active'
→ Normalized: "SELECT id, name FROM users WHERE age > ? AND status = ?"
→ MISS → Generate Plan → Cache

-- Second Request (Reordered)
SELECT id, name FROM users WHERE status = 'pending' AND age > 30
→ Normalized: "SELECT id, name FROM users WHERE age > ? AND status = ?"
→ HIT → Return Cached Plan  ✓ (Same after sorting)
```

#### Scenario 4: Cache Miss Scenarios
```sql
-- Different table
SELECT * FROM users WHERE id = 1
SELECT * FROM orders WHERE id = 1
→ MISS (Different tables)

-- Different columns
SELECT id FROM users WHERE age > 25
SELECT name FROM users WHERE age > 25
→ MISS (Different column lists)

-- Different operators
SELECT * FROM users WHERE age > 25
SELECT * FROM users WHERE age >= 25
→ MISS (Different operators)

-- OR vs AND
SELECT * FROM users WHERE age > 25 OR status = 'active'
SELECT * FROM users WHERE age > 25 AND status = 'active'
→ MISS (Different logical operators)
```

---

## Cache Management

### 1. Concurrency Control

#### ReadWriteLock Strategy
```java
private final ReadWriteLock readWriteLock = new ReentrantReadWriteLock();
```

**Read Operations (get):**
- Multiple threads can hold read locks simultaneously
- No blocking between readers
- Optimized for high read throughput

**Write Operations (put, clear):**
- Exclusive lock - only one writer at a time
- Blocks all readers and other writers
- Ensures consistency during modifications

**Lock Acquisition Pattern:**
```java
// Read Lock
readWriteLock.readLock().lock();
try {
    // Read operation
} finally {
    readWriteLock.readLock().unlock();
}

// Write Lock
readWriteLock.writeLock().lock();
try {
    // Write operation
} finally {
    readWriteLock.writeLock().unlock();
}
```

### 2. Thread Safety Guarantees

| Component | Mechanism | Safety Level |
|-----------|-----------|--------------|
| `QueryPlanCache.cache` | ReadWriteLock | Full thread safety |
| `CacheMetrics` counters | AtomicInteger/AtomicLong | Lock-free, atomic updates |
| `CacheMetrics` averages | volatile double | Visibility guaranteed |
| `QueryPlan` objects | Immutable | Thread-safe by design |
| `NormalizationResult` | Immutable | Thread-safe by design |

### 3. Cache Invalidation Strategies

#### 3a. Manual Cache Clear
```java
public void clear() {
    readWriteLock.writeLock().lock();
    try {
        cache.clear();
        metrics.reset();
    } finally {
        readWriteLock.writeLock().unlock();
    }
}
```

**Use Cases:**
- Complete cache flush during maintenance
- Memory reclamation
- Testing/debugging

**Effects:**
- All entries removed
- Metrics reset to zero
- Next queries will be cache misses

#### 3b. Schema Version Invalidation
```java
private volatile long schemaVersion;

public void invalidateAll() {
    schemaVersion++;  // Atomic increment
}
```

**Use Cases:**
- Schema changes (table alterations, index changes)
- Data model updates
- Privilege changes

**Mechanism:**
- Each cache entry tagged with schema version
- `get()` operation checks: `entry.schemaVersion < currentSchemaVersion`
- Stale entries treated as misses without removal
- Lazy cleanup: Stale entries evicted by LRU naturally

**Advantages:**
- **No Lock Required**: Single volatile write
- **Instant Invalidation**: All existing plans immediately stale
- **Memory Efficient**: No iteration over entries
- **Read Performance**: No impact on read path

#### 3c. Automatic LRU Eviction
```java
protected boolean removeEldestEntry(Map.Entry<Long, CacheEntry> eldest) {
    boolean shouldRemove = size() > maxCapacity;
    if (shouldRemove) {
        metrics.recordEviction();
    }
    return shouldRemove;
}
```

**Triggers:**
- Cache exceeds max capacity
- Automatically called by LinkedHashMap on `put()`

**Selection:**
- Oldest entry by access time (LRU)

**Metrics:**
- Eviction count incremented atomically

### 4. Cache Administration Operations

```java
// Get current metrics
public CacheMetrics getMetrics() {
    metrics.updateCacheSize(cache.size());
    return metrics;
}

// Clear all cache entries
public void clearCache() {
    clear();
}

// Invalidate all plans (schema change)
public void invalidateAll() {
    schemaVersion++;
}
```

### 5. Memory Management

**Per-Entry Memory Footprint:**
```
CacheEntry:
  - Long key: 8 bytes
  - Object reference: 8 bytes
  - QueryPlan object:
    - String planId (UUID): ~50 bytes
    - String normalizedQuery: ~100-500 bytes (avg)
    - Long schemaVersion: 8 bytes
    - Object overhead: ~16 bytes

Total per entry: ~200-600 bytes (average ~300 bytes)
```

**Total Cache Memory (1000 entries):**
- **Estimated**: 300 KB - 600 KB
- **With HashMap overhead**: ~1 MB - 2 MB
- **JVM heap impact**: Minimal for modern servers

**Capacity Planning:**
```
Cache Size    Memory Usage    Suitable For
──────────────────────────────────────────────
100 entries   ~100 KB         Small apps, testing
1,000 entries ~1 MB           Default, typical workload
10,000 entries~10 MB          Large-scale production
100,000 entries~100 MB        Enterprise, high traffic
```

---

## Performance Characteristics

### 1. Time Complexity

| Operation | Best Case | Average Case | Worst Case | Notes |
|-----------|-----------|--------------|------------|-------|
| Cache `get()` | O(1) | O(1) | O(1) | HashMap lookup |
| Cache `put()` | O(1) | O(1) | O(1) | HashMap insertion + eviction |
| Normalization | O(n) | O(n) | O(n²) | n = query length, sorting overhead |
| Cache key generation | O(n) | O(n) | O(n) | n = normalized query length, MD5 hash |

### 2. Space Complexity

| Component | Complexity | Description |
|-----------|------------|-------------|
| Cache storage | O(c) | c = configured capacity |
| Normalization | O(n) | n = query length, AST + parameter list |
| Metrics | O(1) | Fixed number of atomic counters |

### 3. Throughput Benchmarks (Estimated)

**Cache Hit Scenario:**
```
Read lock acquisition:       ~10 ns
HashMap lookup:              ~50 ns
Schema version check:        ~5 ns
Metrics update (atomic):     ~20 ns
Read lock release:           ~10 ns
────────────────────────────────────
Total:                       ~95 ns per request
Throughput:                  ~10 million requests/sec (single-threaded)
```

**Cache Miss Scenario:**
```
Normalization:               ~50 μs (ANTLR parsing)
Plan generation (simulated): ~50 μs - 5 ms (random delay)
Write lock acquisition:      ~20 ns
HashMap insertion:           ~50 ns
Metrics update:              ~20 ns
Write lock release:          ~20 ns
────────────────────────────────────
Total:                       ~100 μs - 5.1 ms per request
Throughput:                  ~200 - 10,000 requests/sec
```

**Mixed Workload (80% hit rate):**
```
Expected latency:            ~20 μs (hit-dominated)
Expected throughput:         ~50,000 requests/sec (multi-threaded)
```

### 4. Scalability Characteristics

**Horizontal Scaling:**
- Stateless service design enables easy replication
- Each instance maintains independent cache
- Load balancer distributes requests
- **Trade-off**: Cache duplication across instances

**Vertical Scaling:**
- ReadWriteLock allows concurrent readers
- Benefits from multi-core CPUs
- Memory-bound by cache capacity setting

**Optimization Opportunities:**
1. **Distributed Cache**: Redis/Memcached for shared cache across instances
2. **Parser Pool**: Reuse ANTLR parser instances to reduce GC pressure
3. **Async Processing**: Non-blocking I/O for higher concurrency
4. **Query Prewarming**: Load frequent queries on startup

---

## Schema Evolution Handling

### 1. Problem Statement

When database schemas change (table alterations, index additions, column renames), cached query plans may become:
- **Invalid**: Reference non-existent columns/tables
- **Suboptimal**: Miss new indexes, use outdated statistics
- **Incorrect**: Return wrong results due to schema mismatches

### 2. Solution: Schema Versioning

```java
private volatile long schemaVersion = 0L;

class CacheEntry {
    QueryPlan queryPlan;
    long schemaVersion;  // Snapshot at insertion time
}
```

**Version Lifecycle:**
1. **Initial State**: `schemaVersion = 0`
2. **Cache Insert**: Entry tagged with current version
3. **Schema Change**: `schemaVersion++` (e.g., 0 → 1)
4. **Cache Lookup**: Compare `entry.schemaVersion < currentSchemaVersion`
   - If true → Treat as MISS
   - If false → Return cached plan

### 3. Invalidation Workflow

```
Time  Event                    schemaVersion  Cache State
────────────────────────────────────────────────────────────────
T0    Server Start             0              Empty
T1    Query A → Plan cached    0              {A: plan1, v=0}
T2    Query B → Plan cached    0              {A: plan1, v=0}, {B: plan2, v=0}
T3    Schema Change (ALTER)    1              {A: plan1, v=0}, {B: plan2, v=0}
T4    Query A → Lookup         1              MISS (v=0 < v=1), Generate new plan
T5    Query A → Plan cached    1              {A: plan3, v=1}, {B: plan2, v=0}
T6    Query B → Lookup         1              MISS (v=0 < v=1), Generate new plan
T7    Query B → Plan cached    1              {A: plan3, v=1}, {B: plan4, v=1}
```

### 4. API Integration

**Trigger Invalidation:**
```bash
# HTTP endpoint (hypothetical)
POST /api/v1/cache/invalidate

# Java API
queryService.invalidateAll();
```

**Integration Points:**
- Database migration scripts
- Schema deployment pipelines
- Admin dashboard/CLI tools

### 5. Advantages of Version-Based Invalidation

| Aspect | Traditional Approach | Version-Based Approach |
|--------|----------------------|------------------------|
| **Lock Duration** | Long (iterate all entries) | None (single write) |
| **Invalidation Time** | O(n) - n cache entries | O(1) - single increment |
| **Memory Cleanup** | Immediate | Lazy (via LRU) |
| **Read Performance** | Blocked during invalidation | Never blocked |
| **Stale Read Risk** | None | None (checked on every read) |

---

## Monitoring and Metrics

### 1. Metrics Collection

```java
class CacheMetrics {
    AtomicInteger cacheHits;
    AtomicInteger cacheMisses;
    AtomicInteger totalQueries;
    AtomicInteger cacheEvictions;
    volatile int currentCacheSize;
    AtomicLong totalNormalizationTimeNs;
    AtomicLong totalPlanGenerationTimeNs;
}
```

### 2. Available Metrics

| Metric | Type | Description | Calculation |
|--------|------|-------------|-------------|
| **Cache Hits** | Counter | Number of successful cache lookups | Increment on `get()` returning entry |
| **Cache Misses** | Counter | Number of failed cache lookups | Increment on `get()` returning empty |
| **Total Queries** | Counter | Total query executions | `hits + misses` |
| **Cache Hit Rate** | Percentage | Efficiency of cache | `(hits / totalQueries) × 100` |
| **Cache Miss Rate** | Percentage | Cache inefficiency | `(misses / totalQueries) × 100` |
| **Cache Size** | Gauge | Current number of entries | Updated on `put()` |
| **Evictions** | Counter | LRU eviction count | Increment on LRU removal |
| **Avg Normalization Time** | Average | Mean query parsing time | `totalNormalizationTimeNs / totalQueries / 1M` (ms) |
| **Avg Plan Generation Time** | Average | Mean plan creation time | `totalPlanGenerationTimeNs / misses / 1M` (ms) |

### 3. Metrics HTTP Endpoint

**Request:**
```bash
GET /api/v1/metrics HTTP/1.1
Host: localhost:8090
```

**Response:**
```json
{
  "cacheHits": 8500,
  "cacheMisses": 1500,
  "totalQueries": 10000,
  "currentCacheSize": 450,
  "cacheEvictions": 50,
  "cacheHitPercentage": 85.0,
  "cacheMissPercentage": 15.0,
  "averageNormalizationTimeMs": 0.045,
  "averagePlanGenerationTimeMs": 2.3
}
```

### 4. Performance Indicators

**Healthy System:**
- Cache hit rate: > 70%
- Average normalization time: < 1 ms
- Average plan generation time: < 5 ms
- Eviction rate: < 5% of cache size per minute

**Warning Signs:**
- Cache hit rate: < 50% → Consider increasing capacity or analyzing query patterns
- High eviction rate → Cache capacity too small for workload
- Increasing miss rate over time → Possible schema changes not invalidated
- Long normalization time → Complex queries or parser bottleneck

### 5. Monitoring Best Practices

**Real-Time Monitoring:**
```bash
# Poll metrics every 10 seconds
while true; do
  curl -s http://localhost:8090/api/v1/metrics | jq '.cacheHitPercentage'
  sleep 10
done
```

**Alerting Thresholds:**
- Cache hit rate drops below 60%
- Average latency exceeds 10 ms
- Eviction rate exceeds 100/minute
- Cache size reaches 95% of capacity

**Dashboard Metrics:**
- Cache hit rate trend (line chart)
- Request throughput (requests/sec)
- Latency percentiles (p50, p95, p99)
- Cache size vs capacity (gauge)

---

## Appendix

### A. Supported SQL Syntax

```sql
-- Basic SELECT
SELECT column1, column2 FROM table_name

-- SELECT with WHERE
SELECT * FROM users WHERE age > 25

-- Multiple conditions (AND)
SELECT name FROM users WHERE age > 18 AND status = 'active'

-- Multiple conditions (OR)
SELECT * FROM orders WHERE status = 'pending' OR status = 'processing'

-- Comparison operators
SELECT * FROM products WHERE price >= 100
SELECT * FROM items WHERE quantity != 0
SELECT * FROM records WHERE deleted <> true

-- NULL handling
SELECT * FROM users WHERE email = NULL

-- String literals
SELECT * FROM customers WHERE name = 'John Doe'

-- Numeric literals (integer and decimal)
SELECT * FROM transactions WHERE amount = 99.99
```

### B. Limitations

**Not Supported:**
- JOINs (INNER, LEFT, RIGHT, FULL)
- Subqueries
- Aggregations (COUNT, SUM, AVG, etc.)
- GROUP BY / HAVING
- ORDER BY / LIMIT / OFFSET
- DISTINCT
- UNION / INTERSECT / EXCEPT
- INSERT / UPDATE / DELETE
- Complex expressions in WHERE clause (e.g., `WHERE price * quantity > 1000`)
- Functions (UPPER, LOWER, DATE functions, etc.)

### C. Configuration Examples

**Small Deployment (1-10 QPS):**
```java
QueryPlanCache cache = new QueryPlanCache(100);
```

**Medium Deployment (10-100 QPS):**
```java
QueryPlanCache cache = new QueryPlanCache(1000);  // Default
```

**Large Deployment (100+ QPS):**
```java
QueryPlanCache cache = new QueryPlanCache(10000);
```

### D. Security Considerations

1. **SQL Injection Prevention**: Not implemented - assumes trusted input
2. **DoS Protection**: No rate limiting - vulnerable to query floods
3. **Memory Limits**: Bounded by cache capacity but not enforced at JVM level
4. **Authentication**: No authentication mechanism - open HTTP endpoint

**Recommendations for Production:**
- Add input validation and SQL injection detection
- Implement rate limiting (e.g., Token Bucket)
- Deploy behind API gateway with authentication
- Configure JVM heap limits (`-Xmx`)

---

## Revision History

| Version | Date | Author | Changes |
|---------|------|--------|---------|
| 1.0 | 2026-01-01 | System | Initial design document |

