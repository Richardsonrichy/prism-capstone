# PRISM LLM Gateway and Semantic Cache

## Capstone Project Verification Report



**Project:** Prism AI Infrastructure  
**Component:** LLM Gateway and Operations Dashboard  

**Verification Status:** Core functional and integration tests completed  

**Date:** 20 December 2026



---



## 1. Project Overview



Prism is an LLM Gateway designed to provide a unified interface for interacting with multiple AI providers. It provides API key authentication, model routing, semantic caching, provider failover, request metering, rate limiting, budget enforcement, and an operations dashboard.



The verification activities focused on validating the gateway's core functionality, reliability, security controls, cost tracking, and dashboard reporting.



## 2. Verification Summary



| Verification Area | Result |

|---|---|

| Gateway compilation and automated tests | 58/58 passed |

| API smoke tests | 18/18 passed |

| Streaming responses | Passed |

| API key authentication | Passed |

| Rate limiting | Passed |

| Monthly budget enforcement | Passed |

| Provider failover | Passed |

| Smart model routing | Passed |

| Semantic cache exact-match | Passed |

| Semantic cache paraphrase matching | Passed |

| Cache tenant isolation | Passed |

| Usage API reconciliation | Passed |

| Dashboard integration | Verified |



## 3. Automated Test Results



### 3.1 Gateway Test Suite



Executed the following command from the gateway directory:



```powershell

mvn clean test

```



**Results:**

- Tests executed: 58

- Failures: 0

- Errors: 0

- Skipped: 0

- Build status: BUILD SUCCESS



### 3.2 API Smoke Test



Executed:



```bash

py scripts/smoke_test.py --url http://localhost:8080 --key "$API_KEY"

```



**Results:**

- Passed: 18

- Warnings: 0

- Failed: 0



The smoke test verified:

- Non-streaming completion responses.

- Required Prism response headers.

- Streaming responses using Server-Sent Events.

- Invalid API key rejection.

- Unknown or disallowed model rejection.

- Semantic cache exact-match behaviour.

- Semantic cache paraphrase behaviour.

- Cache misses for unrelated prompts.



## 4. Semantic Cache Verification



The semantic cache was tested using a dedicated virtual API key.



**Configuration:**

- Embedding model: `nomic-embed-text`

- Similarity threshold: `0.80`

- Cache isolation: Per virtual API key



| Test Scenario | Expected Behaviour | Observed Result |

|---|---|---|

| First request | Provider response and cache miss | Passed |

| Exact repeat | Return cached response | Passed |

| Similar paraphrased prompt | Return semantically matching cached response | Passed |

| Unrelated prompt | Cache miss | Passed |

| Different API key | Do not reuse another tenant's cache | Passed |



### Observed example



Original prompt:



"Explain what an LLM gateway does."



First request:

- Provider: `mock-provider-a`

- Cache status: Miss

- Input tokens: 6

- Output tokens: 18



Exact repeat:

- Provider: `semantic-cache`

- Cache status: Hit

- Cost: $0



Paraphrased prompt:



"Can you describe the purpose of an LLM gateway?"



Result:

- Provider: `semantic-cache`

- Cache status: Hit

- Cost: $0



This confirms that the cache can serve semantically similar prompts without making another provider request for the tested example.



## 5. Smart Routing Evaluation



The routing evaluation used the supplied dataset:



`gateway/src/main/resources/data/routing_eval.jsonl`



The dataset contains 20 labelled test cases, including:

- Simple prompts.

- Long but trivial prompts.

- Short but difficult prompts.

- Complex design and reasoning prompts.

- Algorithm and proof-related prompts.



**Execution command:**



```powershell

mvn "-Dtest=RoutingEvaluationRunnerTest" "-Dsurefire.useFile=false" test

```



### Results



| Metric | Accuracy |

|---|---:|

| Prism heuristic classifier | 100% (20/20) |

| Length-based baseline | 65% (13/20) |

| Short-hard prompts | 100% (5/5) |

| Long-trivial prompts | 100% (3/3) |



The evaluation demonstrates that the implemented heuristic classifier performed better than the length-based baseline on this dataset.



**Note:** The 100% result applies only to these 20 evaluation cases. It should not be interpreted as guaranteed accuracy on arbitrary real-world prompts.



## 6. Provider Failover Verification



Two mock providers were configured:



| Provider | Endpoint | Models |

|---|---|---|

| Provider A | `http://localhost:9001` | alpha-small, alpha-large |

| Provider B | `http://localhost:9002` | beta-small, beta-large |



### Test procedure



1. Started both mock providers.

2. Verified normal requests through Provider A.

3. Stopped Provider A.

4. Submitted a new request through Prism.

5. Verified that Prism routed the request to Provider B.

6. Restarted Provider A and checked provider health.



**Observed result:**

- HTTP status: 200

- Selected provider: `mock-provider-b`

- Cache status: Miss

- Fallback header: `true`



Provider failover was successfully demonstrated.



## 7. Rate Limiting and Load Testing



A dedicated load-test API key was configured with an RPM limit of 10.



**Execution command:**



```bash

py scripts/load_test.py \\

  --url http://localhost:8080 \\

  --key "$LOAD_TEST_KEY" \\

  --model fast \\

  --requests 20 \\

  --concurrency 5 \\

  --rpm-limit 10

```



### Results



| Metric | Result |

|---|---:|

| Total requests | 20 |

| Accepted requests | 10 |

| Rate-limited requests | 10 |

| Average latency | 283 ms |

| P95 latency | 527 ms |

| Burst duration | 0.6 seconds |

| Over-admission | 0 |



The gateway accepted no more than the configured request limit during this test.



## 8. Monthly Budget Enforcement



A dedicated test API key was created with a monthly budget of `$0.000001`.



A request was submitted after configuring the key.



**Observed result:**

- HTTP status: 429

- Error code: `BUDGET_EXCEEDED`

- Error message: Monthly budget exceeded for this virtual key.



The gateway correctly rejected the request after the configured budget was exhausted.



## 9. Usage API Reconciliation



Usage records were checked against the load-test client results.



For the dedicated load-test key, the cumulative usage summary showed:



| Metric | Recorded Value |

|---|---:|

| Successful requests | 30 |

| Rate-limited requests | 30 |

| Input tokens | 360 |

| Output tokens | 793 |

| Total cost | $0.000528 |

| Cache hits | 0 |

| Cache misses | 60 |



The cache was disabled for this test key. The usage API and request logs reflected the expected successful and rejected requests.



## 10. Dashboard Verification



The Prism Operations Dashboard was verified with the following pages:



- Overview

- API Keys

- Usage

- Models

- Providers

- Request Logs

- Settings



### Latest semantic-cache dashboard verification



API key:

- Name: `prism-semantic-final`

- Key ID: 286



| Metric | Dashboard Value |

|---|---:|

| Total requests | 3 |

| Cache hits | 2 |

| Cache misses | 1 |

| Cache hit rate | 66.67% |

| Input tokens | 6 |

| Output tokens | 18 |

| Total cost | $0.000012 |

| Monthly budget | $5.00 |

| Remaining budget | $4.999988 |



The dashboard's request logs showed the original provider request followed by two cache-hit requests. The usage figures reconciled with the three tested API requests.



## 11. Technology Configuration



| Component | Technology |

|---|---|

| Backend | Java and Spring Boot |

| Build tool | Maven |

| Database | MySQL |

| Frontend | React |

| Frontend build tool | Vite |

| Semantic embeddings | Ollama with `nomic-embed-text` |

| Provider integration | OpenAI-compatible API |

| Testing | JUnit and Python smoke/load-test scripts |

| Providers | Two mock provider services |



## 12. Known Limitations



1. **Mock providers:** The current demonstration uses mock providers rather than production commercial LLM providers.

2. **Routing evaluation:** The reported accuracy is based on the supplied 20-case dataset.

3. **Rate limiter:** The current implementation uses in-memory rate-limit state and is intended for a single gateway instance.

4. **Provider health:** The dashboard displays configured provider endpoints; it does not currently represent a continuous live health-monitoring system.

5. **Budget concurrency:** Concurrent in-flight requests may introduce budget overshoot considerations that require further production-level validation.

6. **Streaming failures:** A provider failure after streaming has started should terminate the stream with an error rather than splice a fallback response into the existing stream.

7. **Production deployment:** Distributed deployment, persistent rate-limit coordination, production secrets management, and real-provider integration require additional validation.



## 13. Conclusion



The Prism LLM Gateway has successfully completed its core functional and integration verification.



The gateway demonstrated API key authentication, model aliases, heuristic smart routing, semantic caching, tenant isolation, provider failover, streaming responses, rate limiting, monthly budget enforcement, and usage tracking.



The automated test suite completed with 58 passing tests. The smoke test completed with 18 passing checks. The routing evaluation achieved 100% accuracy on the supplied 20-case dataset, compared with 65% for the length-based baseline.



The operations dashboard successfully displayed API key information, request logs, model usage, cache performance, and cost summaries.



Based on the completed tests, the core Prism capstone functionality is working as expected in the local demonstration environment.



---


