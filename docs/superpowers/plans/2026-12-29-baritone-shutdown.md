# Baritone Client Shutdown Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ensure Minecraft exits cleanly after Baritone drains pending cached chunks and completes final cache saves.

**Architecture:** Add an explicit client-shutdown entry point to Baritone. Each cached world stops its periodic autosave and drains its pack queue before saving; each world provider shuts down all retained `WorldData`, not only the active dimension. The shared executor then shuts down gracefully with a bounded fallback.

**Tech Stack:** Java 25, Minecraft 26.4.1, Mixin, JUnit 4, Gradle.

**Spec:** Approved shutdown design in the conversation dated 2026-12-29.

## Global Constraints

- Preserve normal world/dimension switching and retained `WorldData` reuse.
- Do not shut down shared workers during ordinary world unloads.
- Do not discard queued chunks during normal shutdown.
- Do not push, merge, release, or commit without explicit approval.

## Review Focus

- Shutdown before a cache worker starts: worker must observe closing state and exit.
- Shutdown while packer is blocked on an empty queue: it must wake/check closing and exit.
- Shutdown with queued chunks: all queued chunks must be processed before final save.
- Shutdown while autosave is sleeping or saving: it must stop without racing the final save.
- Multiple cached dimensions/worlds: every retained cache must be closed exactly once.

---

### Task 1: Cache worker shutdown and final save

**Files:**
- Modify: `src/main/java/baritone/cache/CachedWorld.java`
- Modify: `src/main/java/baritone/cache/WorldData.java`
- Test: `src/test/java/baritone/cache/CachedWorldShutdownTest.java`

**Interfaces:**
- `CachedWorld.shutdown()` stops autosave, drains the pack queue, waits for workers, then performs a final save.
- `WorldData.shutdown()` delegates to its cached world.

- [x] Write tests for worker exit, queue draining, and final-save ordering using a small package-private worker lifecycle abstraction if required to keep Minecraft-dependent construction out of unit tests.
- [x] Run the targeted tests and confirm the expected failures.
- [x] Implement lifecycle state and worker completion signaling; make `queueForPacking` reject new work after shutdown begins.
- [x] Run targeted tests and confirm they pass.

### Task 2: Provider and executor shutdown integration

**Files:**
- Modify: `src/main/java/baritone/cache/WorldProvider.java`
- Modify: `src/main/java/baritone/Baritone.java`
- Modify: `src/launch/java/baritone/launch/mixins/MixinMinecraft.java`
- Test: add focused tests for bounded executor termination where feasible.

**Interfaces:**
- `WorldProvider.shutdown()` closes the active world and shuts down all cached `WorldData` retained in the shared world cache.
- `Baritone.shutdown()` shuts down all providers' cache workers, then gracefully terminates the shared executor with a bounded fallback.
- `MixinMinecraft` invokes `Baritone.shutdown()` at the Minecraft `close()` entry point.

- [x] Add regression coverage for executor termination and provider-wide cache enumeration.
- [x] Run targeted tests and confirm expected failures.
- [x] Implement provider shutdown, shared executor termination, and the `Minecraft.close()` injection.
- [x] Verify the injection target exists in the exact 26.4.1 mapped client jar.
- [x] Run targeted tests, full test suite, clean build, and `git diff --check`.
- [x] Review the complete diff for lifecycle races, world-switch regressions, and data-loss paths.

### Task 3: Runtime verification

- [x] Verify built jar includes the updated mixin.
- [x] User confirmed the Pojav/Android runtime tests passed: exiting a world and fully quitting Minecraft.
- [x] Record runtime result: user confirmed the shutdown tests passed; shutdown fix is runtime-verified.
