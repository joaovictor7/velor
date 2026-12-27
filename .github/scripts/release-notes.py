import argparse
import html
import json
import os
import re
import secrets
import subprocess
import unicodedata

LIMIT = 500
CATEGORIES = ("Novidades", "Melhorias", "Correções")
MORE = "• E outros ajustes."
DEFAULT = "Melhorias de estabilidade e pequenos ajustes no app."
FIRST_RELEASE = "Primeira versão do Velor."
DELIVERY_WORKFLOWS = ("beta.yml", "deploy.yml")
DELIVERY_JOB = "Android to Google Play internal testing"
PR_SUFFIX = re.compile(r"\(#(\d+)\)\s*$")
VERSION_TAG = re.compile(r"^v\d+\.\d+\.\d+$")
EMPTY_ITEMS = ("n/a", "na", "nada", "nenhum", "nenhuma", "não se aplica", "sem mudanças", "sem alterações")


def warn(message):
    print("::warning::Release notes: " + " ".join(str(message).split()))


def run(*command):
    return subprocess.run(command, check=True, capture_output=True, encoding="utf-8", timeout=60).stdout.strip()


def api(path):
    return json.loads(run("gh", "api", path))


def fold(text):
    decomposed = unicodedata.normalize("NFKD", text.casefold())
    return "".join(c for c in decomposed if not unicodedata.combining(c)).strip(" :*_.!")


def clean(item):
    text = html.unescape(item)
    text = re.sub(r"^\[[ xX]?\]\s*", "", text.strip())
    text = re.sub(r"!\[[^\]]*\]\([^)]*\)", "", text)
    text = re.sub(r"\[([^\]]*)\](\([^)]*\)|\[[^\]]*\])", r"\1", text)
    text = re.sub(r"<[^<>]*>", "", text)
    text = re.sub(r"(?i)\b(?:https?://|www\.)\S+", "", text)
    text = re.sub(r"\S*@[\w-]+(?:[./][\w-]+)*", "", text)
    text = re.sub(r"(?:\b[\w.-]+/[\w.-]+)?#\d+", "", text)
    text = re.sub(r"[`*]|~~|(?<!\w)_+|_+(?!\w)", "", text)
    text = "".join(" " if c.isspace() else c for c in text if c.isspace() or unicodedata.category(c)[0] != "C")
    text = re.sub(r"\(\s*\)|\[\s*\]", "", text)
    text = re.sub(r"\s+([.,;:!?])", r"\1", " ".join(text.split())).strip(" -–—•|>#")
    if fold(text) in {fold(empty) for empty in EMPTY_ITEMS} or not any(c.isalpha() for c in text):
        return ""
    return text


def section_items(body):
    text = (body or "").replace("\r", "")
    text = re.sub(r"<!--.*?(?:-->|\Z)", "", text, flags=re.S)
    text = re.sub(r"^ {0,3}(```|~~~).*?(?:^ {0,3}\1[^\n]*$|\Z)", "", text, flags=re.S | re.M)
    categories = {fold(name): name for name in CATEGORIES}
    found = []
    level = 0
    category = None
    open_item = False
    for line in text.split("\n"):
        heading = re.match(r"^ {0,3}(#{1,6})\s+(.*?)[\s#]*$", line)
        title = fold(heading.group(2) if heading else line)
        if heading and title == fold("Notas da versão"):
            level, category, open_item = len(heading.group(1)), None, False
        elif level and heading and len(heading.group(1)) <= level:
            level = 0
        elif level and title in categories:
            category, open_item = categories[title], False
        elif level and heading:
            category, open_item = None, False
        elif level and category:
            bullet = re.match(r"^\s*(?:[-*+•]|\d+[.)])(?:\s+(.*))?$", line)
            if bullet:
                found.append([category, bullet.group(1) or ""])
                open_item = True
            elif open_item and line[:1].isspace() and line.strip():
                found[-1][1] += " " + line.strip()
            else:
                open_item = False
    cleaned = ((name, clean(item)) for name, item in found)
    return [(name, item) for name, item in cleaned if item]


def render(chosen):
    blocks = []
    for name in CATEGORIES:
        lines = [f"• {item}" for category, item in chosen if category == name]
        if lines:
            blocks.append("\n".join([name] + lines))
    return "\n\n".join(blocks)


def build_notes(bodies):
    seen = set()
    items = []
    for body in bodies:
        for category, item in section_items(body):
            if fold(item) not in seen:
                seen.add(fold(item))
                items.append((category, item))
    items.sort(key=lambda entry: CATEGORIES.index(entry[0]))
    text = render(items)
    if len(text) <= LIMIT:
        return text or DEFAULT
    chosen = []
    for entry in items:
        if len(render(chosen + [entry])) + len(MORE) + 1 <= LIMIT:
            chosen.append(entry)
    return f"{render(chosen)}\n{MORE}" if chosen else DEFAULT


def pr_numbers(revisions):
    subjects = run("git", "log", "--format=%s", revisions, "--").split("\n")
    matches = (PR_SUFFIX.search(subject) for subject in subjects)
    return list(dict.fromkeys(int(match.group(1)) for match in matches if match))


def merged_body(repository, number):
    try:
        pull = api(f"repos/{repository}/pulls/{number}")
    except subprocess.CalledProcessError as error:
        if "HTTP 404" not in error.stderr:
            raise
        warn(f"#{number} is not a pull request")
        return ""
    return pull["body"] if pull["merged_at"] else ""


# Forks must not reach the store notes: only a pull request opened from this repository's own branch counts.
def branch_bodies(repository, head):
    branch = os.environ.get("GITHUB_REF_NAME", "")
    return [
        pull["body"]
        for pull in api(f"repos/{repository}/commits/{head}/pulls")
        if pull["state"] == "open"
        and pull["head"]["ref"] == branch
        and (pull["head"]["repo"] or {}).get("full_name") == repository
    ]


def last_delivery(repository, head):
    current = os.environ.get("GITHUB_RUN_ID", "")
    runs = [
        found
        for workflow in DELIVERY_WORKFLOWS
        for found in api(f"repos/{repository}/actions/workflows/{workflow}/runs?per_page=50")["workflow_runs"]
    ]
    for found in sorted(runs, key=lambda found: found["created_at"], reverse=True):
        if str(found["id"]) == current or found["head_sha"] == head:
            continue
        jobs = api(f"repos/{repository}/actions/runs/{found['id']}/jobs?per_page=50")["jobs"]
        if any(job["name"].endswith(DELIVERY_JOB) and job["conclusion"] == "success" for job in jobs):
            return found["head_sha"]
    return None


def common_ancestor(commit, head):
    try:
        return run("git", "merge-base", commit, head)
    except subprocess.CalledProcessError:
        run("git", "fetch", "--quiet", "origin", commit)
        return run("git", "merge-base", commit, head)


def beta_notes(repository, head):
    opened = branch_bodies(repository, head)
    delivered = last_delivery(repository, head)
    if delivered:
        numbers = pr_numbers(f"{common_ancestor(delivered, head)}..{head}")
    else:
        numbers = [] if opened else pr_numbers(head)[:1]
    return build_notes(opened + [merged_body(repository, number) for number in numbers])


def release_notes(repository, head):
    current = os.environ.get("GITHUB_REF_NAME", "")
    tags = run("git", "tag", "--merged", head, "--list", "v*", "--sort=-v:refname").split("\n")
    previous = next((tag for tag in tags if tag != current and VERSION_TAG.match(tag)), None)
    if not previous:
        return FIRST_RELEASE
    numbers = pr_numbers(f"refs/tags/{previous}..{head}")
    return build_notes([merged_body(repository, number) for number in numbers])


def publish(text):
    output = os.environ.get("GITHUB_OUTPUT")
    if not output:
        print(text)
        return
    delimiter = f"notes-{secrets.token_hex(16)}"
    with open(output, "a", encoding="utf-8") as file:
        file.write(f"text<<{delimiter}\n{text}\n{delimiter}\n")
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as file:
            file.write(f"### Release notes ({len(text)}/{LIMIT})\n\n~~~~text\n{text}\n~~~~\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("delivery", choices=("beta", "release"))
    delivery = parser.parse_args().delivery
    text = os.environ.get("NOTES_OVERRIDE", "").strip()[:LIMIT]
    if not text:
        try:
            repository = os.environ["GITHUB_REPOSITORY"]
            head = os.environ.get("GITHUB_SHA") or run("git", "rev-parse", "HEAD")
            text = (beta_notes if delivery == "beta" else release_notes)(repository, head)
        except Exception as error:
            warn(f"using the default text ({type(error).__name__}: {getattr(error, 'stderr', None) or error})")
            text = DEFAULT
    publish(text)


if __name__ == "__main__":
    main()
