import React from 'react'
import ReactDOM from 'react-dom/client'
import App from './App'
import { installBrowserDevBridge } from './api/devBridge'
import './styles.css'

installBrowserDevBridge()

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
)
