// Validates the app's GraphQL documents against Annict's schema.
// Usage: node validate_graphql.mjs <schema.graphql> <documents.json>
import { readFileSync } from "node:fs";
import { buildSchema, parse, validate } from "graphql";
const schema = buildSchema(readFileSync(process.argv[2], "utf8"));
const docs = JSON.parse(readFileSync(process.argv[3], "utf8"));
let bad = 0;
for (const [name, text] of Object.entries(docs)) {
  const errors = validate(schema, parse(text));
  console.log(`${errors.length ? "NG" : "ok"} ${name}`);
  for (const e of errors) { bad++; console.log("   ", e.message); }
}
process.exit(bad ? 1 : 0);
