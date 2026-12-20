import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { createServer } from 'node:http'
import { setTimeout as delay } from 'node:timers/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const webDirectory = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const nextCli = path.join(webDirectory, 'node_modules', 'next', 'dist', 'bin', 'next')
const requests = []
let upstreamFailure = false

const upstream = createServer((request, response) => {
  const chunks = []
  request.on('data', (chunk) => chunks.push(chunk))
  request.on('end', () => {
    requests.push(JSON.parse(Buffer.concat(chunks).toString('utf8')))
    if (upstreamFailure) {
      response.writeHead(503, { 'Content-Type': 'application/json' })
      response.end(JSON.stringify({ error: 'mock upstream failure' }))
      return
    }

    response.writeHead(200, { 'Content-Type': 'audio/mpeg' })
    response.end(Buffer.from('mock-mp3-audio'))
  })
})

await new Promise((resolve, reject) => {
  upstream.once('error', reject)
  upstream.listen(0, '127.0.0.1', resolve)
})

const upstreamAddress = upstream.address()
assert(upstreamAddress && typeof upstreamAddress !== 'string')
const upstreamUrl = `http://127.0.0.1:${upstreamAddress.port}/v1/audio/speech`

async function findAvailablePort() {
  const server = createServer()
  await new Promise((resolve, reject) => {
    server.once('error', reject)
    server.listen(0, '127.0.0.1', resolve)
  })
  const address = server.address()
  assert(address && typeof address !== 'string')
  await new Promise((resolve, reject) =>
    server.close((error) => (error ? reject(error) : resolve())),
  )
  return address.port
}

const nextPort = await findAvailablePort()
const baseUrl = `http://127.0.0.1:${nextPort}`
let nextOutput = ''
const nextProcess = spawn(
  process.execPath,
  [nextCli, 'dev', '--hostname', '127.0.0.1', '--port', String(nextPort)],
  {
    cwd: webDirectory,
    env: {
      ...process.env,
      KOKORO_FASTAPI_TTS_ENDPOINT: upstreamUrl,
      KOKORO_TTS_ENDPOINT: '',
      KOKORO_TTS_URL: '',
      KOKORO_TTS_API_KEY: '',
      KOKORO_TTS_MODEL: 'kokoro',
      NEXT_TELEMETRY_DISABLED: '1',
    },
    stdio: ['ignore', 'pipe', 'pipe'],
    windowsHide: true,
  },
)
nextProcess.stdout.on('data', (chunk) => {
  nextOutput = `${nextOutput}${chunk}`.slice(-8000)
})
nextProcess.stderr.on('data', (chunk) => {
  nextOutput = `${nextOutput}${chunk}`.slice(-8000)
})

try {
  let ready = false
  const deadline = Date.now() + 120_000
  while (Date.now() < deadline) {
    if (nextProcess.exitCode !== null) {
      throw new Error(`Next.js exited before readiness.\n${nextOutput}`)
    }
    try {
      const response = await fetch(`${baseUrl}/api/tts`)
      if (response.status === 405) {
        ready = true
        break
      }
    } catch {
      // The development server is still starting.
    }
    await delay(500)
  }
  assert(ready, `Next.js did not become ready in time.\n${nextOutput}`)

  const success = await fetch(`${baseUrl}/api/tts`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      provider: 'kokoro_fastapi',
      text: 'Hello from the route test',
      voice: 'af_heart',
      language: 'en-US',
    }),
  })
  assert.equal(success.status, 200)
  assert.match(success.headers.get('content-type') ?? '', /^audio\/mpeg/)
  assert.equal(await success.text(), 'mock-mp3-audio')
  assert.deepEqual(requests.at(-1), {
    model: 'kokoro',
    input: 'Hello from the route test',
    voice: 'af_heart',
    language: 'en-US',
    response_format: 'mp3',
  })

  const compatibilityRequest = await fetch(`${baseUrl}/api/tts`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ text: 'Request without a provider field' }),
  })
  assert.equal(compatibilityRequest.status, 200)
  assert.equal(requests.at(-1).input, 'Request without a provider field')

  const countBeforeInvalidProvider = requests.length
  const invalidProvider = await fetch(`${baseUrl}/api/tts`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      provider: 'unsupported',
      text: 'Must not reach upstream',
    }),
  })
  assert.equal(invalidProvider.status, 400)
  assert.equal(requests.length, countBeforeInvalidProvider)

  upstreamFailure = true
  const failedUpstream = await fetch(`${baseUrl}/api/tts`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      provider: 'kokoro_fastapi',
      text: 'Exercise the upstream error path',
    }),
  })
  assert.equal(failedUpstream.status, 502)
  assert.match((await failedUpstream.json()).error, /HTTP 503/)
  console.log('Kokoro TTS route integration tests passed.')
} finally {
  if (nextProcess.exitCode === null) {
    nextProcess.kill()
    await Promise.race([
      new Promise((resolve) => nextProcess.once('exit', resolve)),
      delay(5000),
    ])
  }
  await new Promise((resolve, reject) =>
    upstream.close((error) => (error ? reject(error) : resolve())),
  )
}
