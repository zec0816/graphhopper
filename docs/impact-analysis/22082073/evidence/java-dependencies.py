"""Scan committed production Java source for the #3397 dependency evidence."""

import re
import subprocess
import sys
from importlib.metadata import version

from tree_sitter import Language, Parser
import tree_sitter_java


ROOT, REVISION = sys.argv[1:3]
PARSER = Parser(Language(tree_sitter_java.language()))
OWNERS = {
    "GraphHopper", "GraphHopperConfig", "GraphHopperGtfs", "GraphHopperManaged",
    "GraphHopperBundle", "ImportCommand", "OSMReader", "RouteResource",
}
LIFECYCLE = {
    "createElevationProvider", "setElevationProvider", "init", "getEle", "release",
    "importOrLoad", "importAndClose", "load", "process", "importOSM", "readGraph",
    "loadExisting", "flush", "getGraphHopperConfiguration", "getGraphHopper",
}
RECEIVERS = {"", "eleProvider", "reader", "graphHopper", "super", "properties", "configuration", "getGraphHopper()"}
INHERITANCE = {"ElevationProvider", "TileBasedElevationProvider", "AbstractSRTMElevationProvider", "GraphHopper"}


def git(*args):
    return subprocess.check_output(["git", "-C", ROOT, *args])


def name(node, field, source):
    child = node.child_by_field_name(field)
    return source[child.start_byte:child.end_byte].decode("utf-8") if child else ""


def text(node, source):
    return source[node.start_byte:node.end_byte].decode("utf-8")


def visit(node, source, owner, context, hits):
    node_type = node.type
    if node_type in {"class_declaration", "record_declaration", "interface_declaration"}:
        owner = name(node, "name", source)
        context = ""
    if node_type in {"method_declaration", "constructor_declaration"}:
        context = name(node, "name", source)
        if (owner == "GraphHopperConfig" and context in {"getCopyrights", "setCopyrights"}) or (
            owner == "ElevationProvider" and node.parent.type == "interface_body"
        ):
            hits["Attribution surface"].append((node, f"{owner}.{context} declaration"))
    if node_type in {"superclass", "super_interfaces"}:
        target = text(node, source)
        if INHERITANCE.intersection(re.findall(r"\b\w+\b", target)):
            hits["Inheritance"].append((node, f"{owner} {target}"))
    if node_type == "field_declaration":
        declared_type = name(node, "type", source)
        if declared_type == "GraphHopperConfig" and owner.endswith("Resource"):
            hits["Attribution surface"].append((node, f"{owner} field typed {declared_type}"))
    if node_type == "method_invocation":
        method = name(node, "name", source)
        receiver = name(node, "object", source)
        caller = f"{owner}.{context}"
        callee = f"{receiver}.{method}()" if receiver else f"{method}()"
        if method in {"getCopyrights", "setCopyrights"} or (
            method == "jsonObject" and receiver == "ResponsePathSerializer"
        ):
            hits["Attribution surface"].append((node, f"{caller} -> {callee}"))
        if owner in OWNERS and method in LIFECYCLE and receiver in RECEIVERS:
            hits["Import and startup"].append((node, f"{caller} -> {callee}"))
        if owner == "ImportCommand" and method == "importAndClose":
            hits["Import and startup"].append((node, f"{caller} -> {callee}"))
    if node_type == "object_creation_expression":
        target = name(node, "type", source)
        if target in {"GraphHopperManaged", "SkadiProvider", "GraphHopperGtfs"} or target == "ResponsePathSerializer.Info":
            section = "Attribution surface" if target == "ResponsePathSerializer.Info" else "Import and startup"
            hits[section].append((node, f"{owner}.{context} -> new {target}(...)"))
    for child in node.named_children:
        visit(child, source, owner, context, hits)


def main():
    all_paths = git("ls-tree", "-r", "--name-only", "-z", REVISION).decode("utf-8").split("\0")
    paths = [path for path in all_paths if "/src/main/java/" in path and path.endswith(".java")]
    sections = {"Attribution surface": [], "Import and startup": [], "Inheritance": []}
    selected_parse_errors = []

    with subprocess.Popen(
        ["git", "-C", ROOT, "cat-file", "--batch"], stdin=subprocess.PIPE, stdout=subprocess.PIPE
    ) as reader:
        for path in paths:
            reader.stdin.write(f"{REVISION}:{path}\n".encode("utf-8"))
            reader.stdin.flush()
            header = reader.stdout.readline().split()
            if len(header) != 3 or header[1] != b"blob":
                raise RuntimeError(f"Could not read committed blob: {path}")
            source = reader.stdout.read(int(header[2]))
            if reader.stdout.read(1) != b"\n":
                raise RuntimeError(f"Incomplete committed blob: {path}")
            tree = PARSER.parse(source)
            local = {section: [] for section in sections}
            visit(tree.root_node, source, "", "", local)
            if tree.root_node.has_error and any(local.values()):
                selected_parse_errors.append(path)
            for section, hits in local.items():
                for node, label in hits:
                    sections[section].append(f"{path}:{node.start_point.row + 1}  {label}")
        reader.stdin.close()
        if reader.wait():
            raise RuntimeError("git cat-file failed")

    print(f"Tree-sitter {version('tree-sitter')} / Java grammar {version('tree-sitter-java')}")
    print(f"Commit: {git('rev-parse', REVISION).decode().strip()}")
    print(f"Production Java files parsed: {len(paths)}")
    print(f"Files with emitted evidence and parse errors: {len(selected_parse_errors)}")
    for path in selected_parse_errors:
        print(path)
    for section, rows in sections.items():
        print(f"\n[{section}]")
        print("\n".join(rows))


if __name__ == "__main__":
    main()
