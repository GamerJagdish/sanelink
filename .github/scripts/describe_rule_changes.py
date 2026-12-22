"""Checks a new ClearURLs rules file and describes, in Markdown, how it differs from ours.

Usage: describe_rule_changes.py OLD_JSON NEW_JSON UPSTREAM_SHA > body.md

Exits with an error, and so stops the sync, if the new file isn't a usable rules file.
"""
import json
import re
import sys

LIST_FIELDS = {"rules", "rawRules", "referralMarketing", "exceptions", "redirections"}
BOOL_FIELDS = {"completeProvider", "forceRedirection"}
KNOWN_FIELDS = LIST_FIELDS | BOOL_FIELDS | {"urlPattern"}

# GitHub refuses a PR body over 65,536 characters; leave room for what the workflow adds
MAX_LENGTH = 60_000


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def check(data):
    """Returns the providers, or exits if the app couldn't read them."""
    providers = data.get("providers") if isinstance(data, dict) else None
    if not isinstance(providers, dict) or not providers:
        sys.exit("The upstream file has no providers.")
    for name, provider in providers.items():
        if not isinstance(provider, dict) or not isinstance(provider.get("urlPattern"), str):
            sys.exit(f"Provider {name!r} has no urlPattern.")
        for field, value in provider.items():
            if field in LIST_FIELDS:
                valid = isinstance(value, list) and all(isinstance(v, str) for v in value)
            elif field in BOOL_FIELDS:
                valid = isinstance(value, bool)
            else:
                valid = True
            if not valid:
                sys.exit(f"Provider {name!r} has an unexpected value in {field!r}.")
    return providers


def as_lines(value):
    if value is None:
        return []
    values = value if isinstance(value, list) else [value]
    return [v if isinstance(v, str) else json.dumps(v) for v in values]


def diff_provider(old, new):
    """The changed fields as the lines of a diff block."""
    lines = []
    for field in dict.fromkeys([*old, *new]):
        if old.get(field) == new.get(field):
            continue
        before, after = as_lines(old.get(field)), as_lines(new.get(field))
        removed = [f"- {v}" for v in before if v not in after]
        added = [f"+ {v}" for v in after if v not in before]
        lines.append(f"@@ {field} @@")
        lines += removed + added or ["  (only the order or repeats changed)"]
    # Upstream text must stay on its own line, inside the block
    return [re.sub(r"[\r\n]+", " ", line) for line in lines]


def block(name, lines):
    text = "\n".join(lines)
    longest = max((len(run) for run in re.findall("`+", text)), default=0)
    fence = "`" * max(3, longest + 1)
    title = re.sub(r"[`\r\n]", " ", name)
    return f"#### `{title}`\n{fence}diff\n{text}\n{fence}\n"


def main():
    old_path, new_path, sha = sys.argv[1:4]
    old, new = check(load(old_path)), check(load(new_path))

    groups = [
        ("Changed", [n for n in new if n in old and new[n] != old[n]]),
        ("New", [n for n in new if n not in old]),
        ("Removed", [n for n in old if n not in new]),
    ]
    counts = ", ".join(f"{len(names)} {title.lower()}" for title, names in groups if names)

    upstream = "https://github.com/ClearURLs/Rules"
    parts = [
        f"Copies `data.min.json` from [ClearURLs/Rules]({upstream}) at "
        f"[`{sha[:7]}`]({upstream}/commit/{sha}) to `rules/rules.json` "
        f"([upstream history]({upstream}/commits/{sha}/data.min.json)).\n",
        f"**Providers: {counts or 'no differences, only formatting or order'}** ({len(new)} in total)\n",
    ]
    unknown = sorted({f for p in new.values() for f in p} - KNOWN_FIELDS)
    if unknown:
        names = ", ".join("`" + re.sub(r"[`\r\n]", " ", f) + "`" for f in unknown)
        parts.append(f"> [!WARNING]\n> SaneLink doesn't know these upstream fields and ignores them: {names}\n")

    length = sum(map(len, parts))
    cut = False
    for title, names in groups:
        if not names or cut:
            continue
        parts.append(f"### {title}\n")
        for name in names:
            section = block(name, diff_provider(old.get(name, {}), new.get(name, {})))
            length += len(section) + 1
            if length > MAX_LENGTH:
                parts.append("_Too many changes to list here. See the Files changed tab for the rest._\n")
                cut = True
                break
            parts.append(section)

    sys.stdout.reconfigure(encoding="utf-8", newline="\n")
    print("\n".join(parts))


if __name__ == "__main__":
    main()
