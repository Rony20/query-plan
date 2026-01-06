# AI Usage Clarification

## What I Used AI For

I used AI to help with a few specific things where I needed to learn new tech quickly:

**ANTLR Grammar** (`SimpleSQL.g4`)
- Used AI to learn ANTLR syntax since I hadn't worked with it before
- Got help with basic lexer/parser structure
- Then I extended it myself to handle nested queries, subqueries in IN clauses, and scalar subqueries

**Visitor Pattern** (`NormalizingVisitor.java`)
- Got guidance on implementing ANTLR visitor pattern
- AI helped with the basic structure, then I implemented all the actual normalization logic
- The predicate sorting, parameter extraction, and nested query handling are my code

**Documentation** (`CACHING_DESIGN.md`)
- Used AI to format the documentation nicely and create ASCII diagrams

**Test Naming**
- Got suggestions for descriptive test names and edge cases to consider
- I wrote all the actual test implementations

## What I Designed and Built

The core stuff is all mine:

**Cache Implementation** - I designed the LRU eviction using LinkedHashMap, the ReadWriteLock for concurrency (since queries are mostly reads), and the schema version counter for lazy invalidation.

**Metrics** - Decided what to track (hits, misses, evictions, timing) and implemented atomic operations for thread safety.

**Parameter Binding** - Came up with the idea to extract parameters during normalization so query plans can be reused across different values.

**API Server** - Built the REST endpoints using Java's HttpServer (no frameworks) to keep it simple.

**Overall Architecture** - The whole idea of a semantic query cache with normalization, schema versioning, and the way it all fits together is my design.

## Why This Matters

I wanted to be upfront about using AI as a learning tool. I didn't use it to write code I don't understand. Everything AI helped with, I reviewed, modified, extended, and tested myself. The architecture and all key design decisions are mine.