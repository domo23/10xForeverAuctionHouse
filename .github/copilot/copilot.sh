#!/usr/bin/env bash
# Starts Copilot CLI with this project's permission policy.
# Anything not allowed below (curl, wget, git push, ...) still prompts in manual mode.
exec copilot \
  --allow-tool='shell(npm:*)' \
  --allow-tool='shell(npx:*)' \
  --allow-tool='shell(node:*)' \
  --allow-tool='shell(git add)' \
  --allow-tool='shell(git commit)' \
  --allow-tool='shell(git diff)' \
  --allow-tool='shell(git log)' \
  --allow-tool='shell(git status)' \
  --allow-tool='shell(git branch)' \
  --allow-tool='shell(git checkout)' \
  --allow-tool='shell(git stash)' \
  --allow-tool='write' \
  --deny-tool='shell(rm)' \
  "$@"
