# Operator system prompts

Versioned personality/system prompts live here, one file per version:

    operator-system-v1.txt
    operator-system-v2.txt

They are loaded at runtime by the backend (Milestone 6+), never embedded in Kotlin source.
The prompt version in use is recorded per session for debugging.

`operator-system-v1.txt` is the personality, and the newest `operator-decision-*.txt` says when to speak.
