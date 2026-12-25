// Is the description of the events good? node asyncapi.js ../../src/main/resources/META-INF/asyncapi.yaml
import { readFile } from 'node:fs/promises';
import { Parser } from '@asyncapi/parser';

const file = process.argv[2];
const { document, diagnostics } = await new Parser().parse(await readFile(file, 'utf8'));
for (const { code, message, path } of diagnostics) {
  console.log(`${path.join('.')}: ${message} (${code})`);
}
if (!document || diagnostics.length > 0) {
  process.exit(1);
}
console.log(`${file} describes ${document.channels().length} topics, and is good`);
