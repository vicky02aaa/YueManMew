/**
 * Prettier gate for lint-staged.
 * Unlike `prettier --check`, this reports the first mismatching line so a failure
 * contains an actionable `file:line:column` location, which then blocks the commit.
 */
const fs = require('node:fs');
const path = require('node:path');
const prettier = require('prettier');

/** Returns the 1-based line number of the first difference between two texts. */
function firstDifferentLine(actual, expected) {
  const actualLines = actual.split(/\r?\n/);
  const expectedLines = expected.split(/\r?\n/);
  const max = Math.max(actualLines.length, expectedLines.length);
  for (let index = 0; index < max; index += 1) {
    if (actualLines[index] !== expectedLines[index]) {
      return index + 1;
    }
  }
  return 1;
}

/** Checks every staged file passed by lint-staged. */
async function main() {
  const files = process.argv.slice(2);
  let failed = false;

  for (const file of files) {
    const source = fs.readFileSync(file, 'utf8');
    const options = (await prettier.resolveConfig(file)) || {};
    options.filepath = file;
    const formatted = await prettier.format(source, options);
    if (formatted !== source) {
      const line = firstDifferentLine(source, formatted);
      const relative = path.relative(process.cwd(), file).replace(/\\/g, '/');
      process.stderr.write(
        `${relative}:${line}:1 Prettier formatting mismatch; run \`pnpm exec prettier --write ${relative}\`\n`,
      );
      failed = true;
    }
  }

  process.exitCode = failed ? 1 : 0;
}

main().catch((error) => {
  process.stderr.write(`${error && error.stack ? error.stack : String(error)}\n`);
  process.exitCode = 1;
});
