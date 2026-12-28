# AGENTS.md

- After every change, run `tests/ci.sh` and `./verify.sh`. Both leave the focus and the mouse of the user alone.
- Tests on the real desktop (`./bench.sh`: it opens a visible window) are not part of any routine: not after a change, before a release or after a macOS update. Run one only to answer a specific question that the other tests cannot. First tell the user the question, the command and how long it takes the screen, and wait for their yes. Each yes covers that one run; a repeat needs a new one. A question for it is whether a change made the game faster or use less power.
