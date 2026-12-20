# Prism implementation notes

## Seed budget demo adjustment

The runtime copy of `data/seed_keys.json` sets the `budget-demo` tenant budget to
USD 0.00004. This makes the provided mock response (20 input and 50 output
tokens on the alpha-small price tier) affordable once and causes a subsequent
request to be rejected. The original official-pack seed file is retained
unchanged in `official-pack/prism-capstone-main/data/seed_keys.json`.

## Pricing

The gateway loads model prices from `gateway/src/main/resources/data/model_pricing.json`.
Existing internal model identifiers `prism-model-a` and `prism-model-b` are
mapped to the official `alpha-small` and `alpha-large` price rows.

## Embeddings

Ollama embeddings are used when the configured local Ollama service responds.
If Ollama is unavailable, the gateway uses deterministic normalized token and
bigram feature vectors as a local semantic approximation. This is not a
substitute for a production embedding model, but it supports local demo and
paraphrase matching without an external dependency.

## Budget concurrency

In-flight estimated spend is reserved under a per-virtual-key lock. This prevents
concurrent requests in a single gateway process from all observing the same
remaining budget. For multi-instance deployments, reservations must be moved to
a shared transactional store.
