# JULI 0.0.23 development notes

JULI uses the existing Kotlin and Compose app under `com.phoneuse`. The agent loop retains single ownership of interactive Android actions. The background data service supports read-only work started by the user. Checkpoints record interruption and link back to the original chat turn. Review and resend from the composer to start a fresh run.

## NVIDIA model behavior

Set the user's NVIDIA key in JULI Settings. JULI requests `/v1/models`, filters the chat catalog, and caches it for 15 minutes in the process. Automatic routing considers models listed for that account and skips known tool incompatibilities. Model defaults remain useful when the catalog cannot be loaded. Test Connection verifies the key with a chat request because NVIDIA can serve the model listing without authenticating the key. Discovery can run explicit probes against up to eight models. The tool probe requires an actual call to the diagnostic function. The app keeps NVIDIA requests on NVIDIA NIM and exposes connection and usage errors. The catalog does not establish account pricing, which depends on NVIDIA account terms.

## Open-source projects reviewed

| Project | License and implementation | Relevance to JULI |
| --- | --- | --- |
| [AppAgent](https://github.com/TencentQQGYLab/AppAgent) | MIT, Python | Multimodal screen observations and mobile task benchmarks. |
| [Mobilerun (formerly DroidRun)](https://github.com/droidrun/mobilerun) | MIT, Python | Action grounding and ADB-based device benchmarks. |
| [AutoGen](https://github.com/microsoft/autogen) | Repository reports CC-BY-4.0 and is archived | Examples of agent delegation. Its README directs users to Microsoft Agent Framework. |
| [CrewAI](https://github.com/crewAIInc/crewAI) | MIT, Python | Explicit role and workflow boundaries. |
| [LangGraph](https://github.com/langchain-ai/langgraph) | MIT, Python | Checkpoint and recovery semantics for long-running workflows. |
| [Browser Use](https://github.com/browser-use/browser-use) | MIT, Python | Browser observation and verification patterns. |
| [MCP servers](https://github.com/modelcontextprotocol/servers) | TypeScript, licenses vary by server | Tool schema and capability discovery examples for the existing MCP client. |
| [Tesseract](https://github.com/tesseract-ocr/tesseract) | Apache-2.0, C++ | An OCR candidate that requires maintained Android bindings and language assets. |
| [llama.cpp](https://github.com/ggml-org/llama.cpp) | MIT, C++ | A local inference candidate that requires Android ABI and memory testing. |
| [AndroidWorld](https://github.com/google-research/android_world) | Apache-2.0, Python | Additional device scenarios and reproducible task conditions. |

These were reviewed as references. The release does not add any of their runtimes or dependencies.

## Verification and backlog

Run the debug build, JVM suite and both lint variants with `./gradlew assembleDebug testDebugUnitTest lintDebug lintRelease`. The [background checklist](juli-background-modes.md) covers Android interactions that require a physical device or emulator. Verify NVIDIA capabilities against the intended account. Use the [evaluation corpus](juli-agent-evaluation.md) for reproducible offline checks and live model comparisons.

Follow-up work includes process-death recovery for eligible data tasks, a broader specialist architecture with scoped context and parallel read-only work, on-device OCR, licensed image previews in chat, more file and document tools, chat branching, and Android 12–16 instrumentation runs. Measure device latency, memory and battery usage alongside completion and recovery rates.
