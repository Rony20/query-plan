## AI USAGE

### ANTLR
1. I have used AI to help generate [SimpleSQL.g4](src/main/antlr/SimpleSQL.g4) grammar file for simple SQL. I have used AI here because I was not fluent in generating antlr grammar, and to get this project working I needed better grammar.
2. I have also used AI to know how I can convert SQL query to a normalized query, which helped me build [NormalizingVisitor.java](src/main/java/com/queryPlan/parser/NormalizingVisitor.java)

### Tests
1. I have taken the help of an AI to suggest the name of the test cases in test suite [test](src/test)

### Document
1. [CACHING_DESIGN.md](CACHING_DESIGN.md) is generated using AI for better diagrams and readability.

## My Design decisions
1. [QueryPlanCache.java](src/main/java/com/queryPlan/cache/QueryPlanCache.java) was build by my own design decisions.
   1. I designed the LRU cache to cache the most relevant queries.
   2. Reentrant locks were added to allow multiple reads, and only when writing the cache, other read and write will be blocked.
   3. Schema version validation was added to invalidate the cache when underlying schema for the queries change.
2. [CacheMetrics.java](src/main/java/com/queryPlan/cache/CacheMetrics.java) is implemented to track the caching performance and matrics.
3. [ParameterBinding.java](src/main/java/com/queryPlan/model/ParameterBinding.java) is added to extract the parameters from the query, which later can be used to execute the query plan.
4. [QueryPlan.java](src/main/java/com/queryPlan/model/QueryPlan.java) is just a mock class for the query plan, because focus here was the caching mechanism.
5. [server](src/main/java/com/queryPlan/server) is implemented to expose the API's for the query service.