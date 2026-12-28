// The exam, with the program that TeaVM made. It must give the score of the README.
// mvn -Pweb process-classes && node src/test/js/exam.mjs
import {readFileSync} from 'node:fs'
import {availableParallelism} from 'node:os'
import {fileURLToPath} from 'node:url'
import {isMainThread, parentPort, Worker} from 'node:worker_threads'

const CASES = 16

if (isMainThread) {
  const marks = {}
  let next = 0
  await Promise.all(Array.from({length: Math.min(8, Math.max(2, availableParallelism() >> 1))}, () => new Promise((fine, bad) => {
    const worker = new Worker(fileURLToPath(import.meta.url))
    const give = () => next < CASES ? worker.postMessage(['examen', String(next++)]) : worker.terminate().then(fine)
    worker.on('error', bad)
    worker.on('message', text => { const one = JSON.parse(text); marks[one.id] = one.mark ?? one.failure; give() })
    give()
  })))
  const ids = Object.keys(marks).sort()
  const wrong = ids.filter(id => marks[id] !== (id[0] === 'D' ? 'FOUND' : 'CLEAN'))
  console.log(ids.map(id => id + ' ' + marks[id]).join('\n'))
  if (ids.length !== CASES || wrong.length) throw new Error('Not the score of the README: ' + wrong)
} else {
  globalThis.self = {postMessage: text => parentPort.postMessage(text)}
  ;(0, eval)(readFileSync(new URL('../../../target/web/bess.js', import.meta.url), 'utf8') + '\nmain()')
  parentPort.on('message', data => self.onmessage({data}))
}
