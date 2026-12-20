# Chispa Deferred Features

This repository holds features and assets that were temporarily removed from the main FreeLingo fork (`maxteel122343/freelingo`) to reduce the file count for AI Studio / coding agents.

The core Chispa work (LLM swap to Qwen uncensored, roast system prompt, ultra-minimal light UI, memory layer, "open and talk" flow) stays in the main fork.

## What was deferred

- **Grammar library / Phrasebook** — personal grammar references and phrasebook
- **Games** — Error Detective, Sentence Order, Vocabulary Pairs
- **Role-plays / Situations** — the 50 everyday situation voice practices
- **Blender assets** — 3D mascot models and animations (`blender/`)
- **Docs site** — GitHub Pages landing (`docs/`)
- **Heavy changelog and most specs** — non-essential specification files
- **Full multi-language message catalogs** — keep only essential languages in the main repo
- **Admin analytics & marketing emails**

## How to re-integrate later

1. Once the core MVP is working in the main fork, copy the relevant modules back.
2. Wire the routes, navigation, and database tables as needed.
3. The main repo has a note pointing here so the coding agent knows these features exist but are out of scope for the first pass.

Main fork: https://github.com/maxteel122343/freelingo
