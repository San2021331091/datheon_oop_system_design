const { spawn } = require('node:child_process')
const electronPath = require('electron')
const environment = { ...process.env }

// Some IDE and CI shells set this flag globally for Electron-based tools.
// The desktop runtime needs it removed or Electron starts as plain Node.js.
delete environment.ELECTRON_RUN_AS_NODE

const child = spawn(electronPath, process.argv.slice(2), { stdio: 'inherit', env: environment })
child.on('error', (error) => {
  console.error('Could not start Electron:', error.message)
  process.exitCode = 1
})
child.on('exit', (code, signal) => {
  if (code !== 0) console.error(`Electron exited with code ${code ?? 'unknown'}${signal ? ` (${signal})` : ''}.`)
  process.exitCode = code ?? 1
})
