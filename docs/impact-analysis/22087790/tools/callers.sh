#!/usr/bin/env bash
# callers.sh - bytecode "Call Hierarchy": list every method whose compiled code calls <Owner>.<method>,
# either directly (invokevirtual/-static/-special/-interface) or as a method reference (Owner::method).
#
# Usage:   callers.sh <internal/Owner/Name> <method>
# Example: callers.sh com/graphhopper/util/PathMerger doWork
#
# Run it in a directory that contains classes/ (the compiled .class files) and classlist.txt
# (one fully-qualified class name per line). Needs a JDK's javap on the PATH.
# Not visible: calls made by reflection (e.g. Jersey calling RouteResource.doGet) and calls compiled
# against a subtype of <Owner> (javap names the static receiver type). Overloads are merged by name;
# code inside a lambda is reported under its synthetic method lambda$<enclosing>$<n>.
set -euo pipefail
if [ $# -ne 2 ]; then sed -n '5,6s/^# //p' "$0" >&2; exit 2; fi
if [ ! -d classes ] || [ ! -f classlist.txt ]; then
  echo "callers.sh: classes/ or classlist.txt not found in $(pwd)" >&2; exit 2
fi

xargs javap -v -p -cp classes < classlist.txt | awk -v owner="$1" -v meth="$2" '
  function report(m,   key, c) {
    key = cls "." m
    if (key in seen) return
    seen[key] = 1; n++; c = key; sub(/^com\.graphhopper\./, "", c)
    printf "  %-60s calls %s.%s()\n", c "()", short, meth
  }
  function flush(   i) {                        # end of a class: resolve method references
    for (i = 1; i <= nd; i++) if (dynBsm[i] in hitBsm) report(dynM[i])
    nd = 0; delete hitBsm
  }
  BEGIN { short = owner; sub(/.*\//, "", short) }
  /^Classfile / { flush() }
  # class header, e.g. "public final class com.x.Foo<T> extends ..."
  /^([a-z-]+ )*(class|interface) / {
    for (i = 1; i <= NF; i++) if ($i == "class" || $i == "interface") { cls = $(i + 1); break }
    sub(/<.*/, "", cls); self = cls; gsub(/\./, "/", self); simple = cls; sub(/.*\./, "", simple)
  }
  # method header, e.g. "  public void run(...) throws java.lang.Exception;" or "  static {};"
  /^  [^ #].*\)( throws [^;]*)?;$/ || /^  static \{\};$/ {
    m = $0; sub(/\(.*/, "", m); sub(/.* /, "", m); sub(/.*\./, "", m)
    m = (m == "{};") ? "<clinit>" : (m == simple) ? "<init>" : m
  }
  # direct call: "invokevirtual #12  // Method com/x/Owner.name:(...)"; same-class calls omit the owner
  / invoke(virtual|static|special|interface) / && match($0, /\/\/ (Interface)?Method [^:]+:/) {
    t = substr($0, RSTART, RLENGTH - 1); sub(/.* /, "", t)
    if (t !~ /\./) t = self "." t
    if (t == owner "." meth) report(m)
  }
  # method reference / lambda call site: "invokedynamic #7, 0  // InvokeDynamic #3:..."
  / invokedynamic / && match($0, /InvokeDynamic #[0-9]+:/) {
    nd++; dynM[nd] = m; dynBsm[nd] = substr($0, RSTART + 15, RLENGTH - 16)
  }
  # BootstrapMethods table: "  3: #45 REF_invokeStatic ..." then "      #52 REF_invokeVirtual com/x/Owner.name:..."
  /^  [0-9]+: #[0-9]+ REF_/ { bsm = $1; sub(/:/, "", bsm) }
  /^      #[0-9]+ REF_invoke/ && index($0, " " owner "." meth ":") { hitBsm[bsm] = 1 }
  END { flush(); printf "  => %d calling method(s)\n", n }'
