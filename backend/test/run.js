// Runs Prisma migrations and Jest against the local test PostgreSQL database.
// Defaults are local-only development values and can be overridden by env vars.
const { spawnSync } = require('child_process');

const env = {
  ...process.env,
  NODE_ENV: 'test',
  JWT_SECRET: process.env.JWT_SECRET || 'test-secret-for-habitwork-phase-08-1234567890',
  DATABASE_URL:
    process.env.DATABASE_URL ||
    'postgresql://habitwork:habitwork@localhost:55432/habitwork_test',
};

function run(cmd, args) {
  const result = spawnSync(cmd, args, { stdio: 'inherit', env, shell: process.platform === 'win32' });
  if (result.status !== 0) process.exit(result.status ?? 1);
}

run('npx', ['prisma', 'migrate', 'deploy']);
run('npx', ['jest', '--runInBand']);
