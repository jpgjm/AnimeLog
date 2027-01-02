#!/usr/bin/env python3
"""Extracts the GraphQL documents from AnnictQueries.kt as JSON (name -> document) for validate_graphql.mjs."""
import json, re, sys
src = open(sys.argv[1], encoding="utf-8").read().replace("${'$'}", "$")
consts = {m.group(1): m.group(2) for m in re.finditer(r'const val (\w+) = """(.*?)"""', src, re.S)}
docs = {}
for m in re.finditer(r'const val (\w+) = """.*?"""(\s*\+\s*(\w+))?', src, re.S):
    name, extra = m.group(1), m.group(3)
    if name == "WORK_SUMMARY": continue
    docs[name] = consts[name] + (consts[extra] if extra else "")
json.dump(docs, sys.stdout, indent=1)
