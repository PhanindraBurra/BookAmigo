import { registerHooks } from 'node:module';
import { existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

registerHooks({
  resolve(specifier, context, nextResolve) {
    if (context.parentURL?.includes('node_modules')) {
      return nextResolve(specifier, context);
    }
    if (specifier.startsWith('.') && !specifier.endsWith('.ts') && !specifier.endsWith('.mjs') && !specifier.endsWith('.js')) {
      const candidate = new URL(`${specifier}.ts`, context.parentURL);
      if (existsSync(fileURLToPath(candidate))) {
        return nextResolve(candidate.href, context);
      }
      const jsCandidate = new URL(`${specifier}.js`, context.parentURL);
      if (existsSync(fileURLToPath(jsCandidate))) {
        return nextResolve(jsCandidate.href, context);
      }
      const indexCandidate = new URL(`${specifier}/index.ts`, context.parentURL);
      if (existsSync(fileURLToPath(indexCandidate))) {
        return nextResolve(indexCandidate.href, context);
      }
    }
    return nextResolve(specifier, context);
  },
});
