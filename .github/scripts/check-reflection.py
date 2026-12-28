#!/usr/bin/env python3
"""Check this repository's own Java/Kotlin source for reflection boundaries."""

from pathlib import Path
import re
import sys

PATTERNS = [
    r"java\.lang\.reflect", r"kotlin\.reflect", r"\bClass\s*\.\s*forName\s*\(",
    r"\.\s*getDeclared(?:Field|Fields|Method|Methods|Constructor|Constructors|Classes|Annotations?)\s*\(",
    r"\.\s*get(?:Field|Fields|Method|Methods|Constructor|Constructors|Classes|RecordComponents|Annotations?)\s*\(",
    r"\.\s*(?:isAnnotationPresent|getSuperclass|getInterfaces|getTypeParameters|getEnclosingClass|getDeclaringClass|getNestHost|getNestMembers)\s*\(",
    r"\.\s*(?:setAccessible|trySetAccessible)\s*\(", r"\bProxy\s*\.\s*newProxyInstance\s*\(",
    r"\.\s*loadClass\s*\(", r"\bMethodHandles\b|\bVarHandle\b|\bsun\.misc\.Unsafe\b",
    r"\bjavaClass\s*(?:\?\s*)?\.\s*(?:methods|declaredMethods|fields|declaredFields)\b",
    r"::class\.(?:members|memberFunctions|memberProperties)\b",
]


def source_only(text: str, kotlin: bool = False) -> str:
    """Mask literals/comments, preserving offsets and executable template expressions."""
    out = [c if c == "\n" else " " for c in text]
    n = len(text)

    def quoted(i, quote):
        i += len(quote)
        while i < n:
            if text.startswith(quote, i):
                return i + len(quote)
            if len(quote) == 1 and quote != "`" and text[i] == "\\":
                i += 2
            elif kotlin and quote.startswith('"') and text.startswith("${", i):
                i = code(i + 2, True)
            else:
                i += 1
        return i

    def code(i, template=False):
        depth = 0
        while i < n:
            if text.startswith("//", i):
                end = text.find("\n", i + 2)
                i = n if end < 0 else end
            elif text.startswith("/*", i):
                i += 2
                nested = 1
                while i < n and nested:
                    if kotlin and text.startswith("/*", i):
                        nested += 1
                        i += 2
                    elif text.startswith("*/", i):
                        nested -= 1
                        i += 2
                    else:
                        i += 1
            elif text.startswith('"""', i):
                i = quoted(i, '"""')
            elif text[i] in ('"', "'") or (kotlin and text[i] == "`"):
                i = quoted(i, text[i])
            else:
                if template and text[i] == "}" and depth == 0:
                    return i + 1
                depth += (text[i] == "{") - (text[i] == "}")
                out[i] = text[i]
                i += 1
        return i

    code(0)
    return "".join(out)


def main() -> int:
    violations = []
    files = sorted(path for path in Path("src").rglob("*") if path.suffix in {".java", ".kt", ".kts"})
    for path in files:
        code = source_only(path.read_text(encoding="utf-8"), path.suffix != ".java")
        for pattern in PATTERNS:
            for match in re.finditer(pattern, code):
                violations.append(f"{path}:{code.count(chr(10), 0, match.start()) + 1}: {pattern}")
    if violations:
        print("\n".join(violations), file=sys.stderr)
        return 1
    print(f"Reflection boundary passed for {len(files)} source files")
    return 0


if __name__ == "__main__":
    sys.exit(main())
