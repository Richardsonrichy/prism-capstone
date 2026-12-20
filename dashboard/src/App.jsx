
import { useState } from 'react'
import './App.css'

const navigation = [
  {
    section: 'WORKSPACE',
    items: [
      { name: 'Overview', icon: '◫' },
      { name: 'API Keys', icon: '⚿' },
      { name: 'Usage', icon: '▥' },
      { name: 'Models', icon: '◈' },
    ],
  },
  {
    section: 'MANAGEMENT',
    items: [
      { name: 'Providers', icon: '⬡' },
      { name: 'Request Logs', icon: '≡' },
      { name: 'Settings', icon: '⚙' },
    ],
  },
]

const traffic = [32, 45, 38, 58, 48, 72, 62, 85, 68, 78, 55, 92]

function App() {
  const [activePage, setActivePage] = useState('Overview')
  const [usage, setUsage] = useState(null)
  const [logs, setLogs] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [apiKey, setApiKey] = useState('')
  const [adminToken, setAdminToken] = useState('')
  const [virtualKeys, setVirtualKeys] = useState([])
  const [keysLoading, setKeysLoading] = useState(false)
  const [keysError, setKeysError] = useState('')
  const [keysMessage, setKeysMessage] = useState('')
  const [showCreateKey, setShowCreateKey] = useState(false)
  const [newSecret, setNewSecret] = useState('')
  const [creatingKey, setCreatingKey] = useState(false)
  const [newKey, setNewKey] = useState({
    name: '',
    monthlyBudgetUsd: '10',
    rpmLimit: '60',
    tpmLimit: '100000',
    cacheEnabled: true,
    cacheThreshold: '0.8',
    allowedModels: 'fast, smart, auto',
  })

  const apiUrl = import.meta.env.VITE_PRISM_API_URL || '/api'

  async function fetchDashboardData(key = apiKey) {
    if (!key.trim()) {
      setError('Please enter your virtual API key.')
      return
    }

    setLoading(true)
    setError('')

    try {
      const headers = {
        Authorization: `Bearer ${key.trim()}`,
        'Content-Type': 'application/json',
      }

      const [usageResponse, logsResponse] = await Promise.all([
        fetch(`${apiUrl}/v1/usage/summary`, { headers }),
        fetch(`${apiUrl}/v1/usage/logs`, { headers }),
      ])

      if (!usageResponse.ok) {
        throw new Error(`Usage API returned HTTP ${usageResponse.status}`)
      }

      if (!logsResponse.ok) {
        throw new Error(`Request Logs API returned HTTP ${logsResponse.status}`)
      }

      const usageData = await usageResponse.json()
      const logsData = await logsResponse.json()

      setUsage(usageData)
      setLogs(Array.isArray(logsData) ? logsData : [])
    } catch (err) {
      setError(err.message || 'Unable to connect to Prism backend')
    } finally {
      setLoading(false)
    }
  }

  async function loadVirtualKeys(token = adminToken) {
    if (!token.trim()) {
      setKeysError('Enter your admin token to load API keys.')
      return
    }

    setKeysLoading(true)
    setKeysError('')
    setKeysMessage('')

    try {
      const response = await fetch(`${apiUrl}/admin/virtual-keys`, {
        headers: { 'X-Admin-Token': token.trim() },
      })
      if (!response.ok) {
        throw new Error(response.status === 401
          ? 'Admin token is invalid.'
          : `API Keys API returned HTTP ${response.status}`)
      }
      const data = await response.json()
      setVirtualKeys(Array.isArray(data) ? data : [])
    } catch (err) {
      setKeysError(err.message || 'Unable to load API keys.')
    } finally {
      setKeysLoading(false)
    }
  }

  async function createVirtualKey(event) {
    event.preventDefault()
    setCreatingKey(true)
    setKeysError('')
    setKeysMessage('')
    setNewSecret('')

    try {
      const response = await fetch(`${apiUrl}/virtual-keys`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Admin-Token': adminToken.trim(),
        },
        body: JSON.stringify({
          name: newKey.name.trim(),
          monthlyBudgetUsd: Number(newKey.monthlyBudgetUsd),
          rpmLimit: Number(newKey.rpmLimit),
          tpmLimit: Number(newKey.tpmLimit),
          cacheEnabled: newKey.cacheEnabled,
          cacheThreshold: Number(newKey.cacheThreshold),
          allowedModels: newKey.allowedModels.split(',').map((model) => model.trim()).filter(Boolean),
        }),
      })

      if (!response.ok) {
        const message = await response.text()
        throw new Error(message || `Create API returned HTTP ${response.status}`)
      }

      const created = await response.json()
      setNewSecret(created.apiKey || created.secretKey || '')
      setKeysMessage(`API key ${created.name || newKey.name} created successfully. Copy the secret now; it may only be shown once.`)
      setNewKey({
        name: '', monthlyBudgetUsd: '10', rpmLimit: '60', tpmLimit: '100000',
        cacheEnabled: true, cacheThreshold: '0.8', allowedModels: 'fast, smart, auto',
      })
      await loadVirtualKeys()
    } catch (err) {
      setKeysError(err.message || 'Unable to create API key.')
    } finally {
      setCreatingKey(false)
    }
  }

  async function deactivateVirtualKey(id) {
    if (!window.confirm(`Deactivate API key ${id}? This cannot be undone from this screen.`)) return

    setKeysError('')
    setKeysMessage('')
    try {
      const response = await fetch(`${apiUrl}/admin/virtual-keys/${id}/deactivate`, {
        method: 'PATCH',
        headers: { 'X-Admin-Token': adminToken.trim() },
      })
      if (!response.ok) {
        const message = await response.text()
        throw new Error(message || `Deactivate API returned HTTP ${response.status}`)
      }
      setKeysMessage(`API key ${id} deactivated.`)
      await loadVirtualKeys()
    } catch (err) {
      setKeysError(err.message || 'Unable to deactivate API key.')
    }
  }

  async function copySecret() {
    try {
      await navigator.clipboard.writeText(newSecret)
      setKeysMessage('Secret copied to clipboard. Store it securely; it will not be shown again.')
    } catch {
      setKeysError('Clipboard access failed. Select and copy the secret manually.')
    }
  }

  const totalTokens = usage
    ? Number(usage.totalInputTokens || 0) +
      Number(usage.totalOutputTokens || 0)
    : 0

  const metrics = usage
    ? [
        {
          label: 'Total Requests',
          value: Number(usage.totalRequests || 0).toLocaleString(),
          icon: '↗',
          description: 'Requests this month',
        },
        {
          label: 'Tokens Processed',
          value: totalTokens.toLocaleString(),
          icon: '◈',
          description: `Input: ${Number(usage.totalInputTokens || 0).toLocaleString()} · Output: ${Number(usage.totalOutputTokens || 0).toLocaleString()}`,
        },
        {
          label: 'Total Spend',
          value: `$${Number(usage.totalCostUsd || 0).toFixed(6)}`,
          icon: '$',
          description: 'Current month spending',
        },
        {
          label: 'Remaining Budget',
          value: `$${Number(usage.remainingBudgetUsd || 0).toFixed(6)}`,
          icon: '◉',
          description: `Monthly budget: $${Number(usage.monthlyBudgetUsd || 0).toFixed(6)}`,
        },
      ]
    : []

  function formatTimestamp(timestamp) {
    if (!timestamp) return '—'
    return new Date(timestamp).toLocaleString()
  }

  function renderRequestTable(requests) {
    return (
      <div className="table-wrapper">
        <table>
          <thead>
            <tr>
              <th>REQUEST ID</th>
              <th>REQUESTED MODEL</th>
              <th>RESOLVED MODEL</th>
              <th>PROVIDER</th>
              <th>STATUS</th>
              <th>INPUT TOKENS</th>
              <th>OUTPUT TOKENS</th>
              <th>COST</th>
              <th>TIME</th>
            </tr>
          </thead>

          <tbody>
            {loading && (
              <tr>
                <td colSpan="9">Loading request records...</td>
              </tr>
            )}

            {!loading && requests.length === 0 && (
              <tr>
                <td colSpan="9">No request records found.</td>
              </tr>
            )}

            {!loading && requests.map((log, index) => (
              <tr key={log.requestId || index}>
                <td className="request-id">{log.requestId || '—'}</td>
                <td>{log.requestedModel || log.model || 'Unknown'}</td>
                <td>{log.model || 'Unknown'}</td>
                <td>{log.providerName || '—'}</td>
                <td>{log.status || '—'}</td>
                <td>{Number(log.inputTokens || 0).toLocaleString()}</td>
                <td>{Number(log.outputTokens || 0).toLocaleString()}</td>
                <td className="cost-cell">
                  ${Number(log.costUsd || 0).toFixed(6)}
                </td>
                <td>{formatTimestamp(log.createdAt)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    )
  }

  const fieldStyle = { display: 'block', width: '100%', marginTop: '6px', padding: '10px', border: '1px solid #d7dce3', borderRadius: '8px' }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-icon">P</div>
          <div>
            <h2>prism<span>.</span></h2>
            <p>AI GATEWAY</p>
          </div>
        </div>

        <div className="workspace-label">WORKSPACE</div>

        <div className="workspace-switch">
          <div className="workspace-avatar">P</div>
          <div className="workspace-info">
            <strong>Personal Workspace</strong>
            <small>Free Plan</small>
          </div>
          <span>⌄</span>
        </div>

        <nav>
          {navigation.map((group) => (
            <div className="nav-group" key={group.section}>
              <p className="nav-heading">{group.section}</p>

              {group.items.map((item) => (
                <button
                  key={item.name}
                  className={`nav-item ${activePage === item.name ? 'active' : ''}`}
                  onClick={() => setActivePage(item.name)}
                >
                  <span className="nav-icon">{item.icon}</span>
                  {item.name}

                  {item.name === 'Request Logs' && (
                    <span className="nav-count">{logs.length}</span>
                  )}
                </button>
              ))}
            </div>
          ))}
        </nav>

        <div className="sidebar-bottom">
          <div className="upgrade-card">
            <div className="upgrade-icon">✦</div>
            <strong>Need more power?</strong>
            <p>Upgrade your workspace to unlock more capabilities.</p>
            <button onClick={() => setActivePage('Settings')}>
              Explore plans ↗
            </button>
          </div>

          <div className="profile">
            <div className="profile-avatar">PR</div>
            <div>
              <strong>Prism Admin</strong>
              <small>Administrator</small>
            </div>
            <span>•••</span>
          </div>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div className="breadcrumb">
            Workspace <span>/</span> <strong>{activePage}</strong>
          </div>

          <div className="topbar-right">
            <div className="system-status">
              <span className="status-dot"></span>
              All systems operational
            </div>

            <button className="icon-button" aria-label="Notifications">
              ♧
            </button>

            <div className="top-avatar">PR</div>
          </div>
        </header>

        <div className="dashboard-content">
          <section className="page-heading">
            <div>
              <p className="eyebrow">YOUR AI INFRASTRUCTURE</p>
              <h1>{activePage}</h1>
              <p className="page-description">
                Monitor and manage your AI gateway performance.
              </p>
            </div>

            <button className="date-button">◷ This month⌄</button>
          </section>

          {error && <p className="error-message">{error}</p>}

          {activePage === 'Overview' && (
            <>
              <section className="panel requests-panel" style={{ padding: '20px', marginBottom: '20px' }}>
                <div className="panel-heading">
                  <div>
                    <h3>Connect to Prism Gateway</h3>
                    <p>Enter your virtual API key to load usage and request analytics.</p>
                  </div>
                </div>
                <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap' }}>
                  <input
                    type="password"
                    value={apiKey}
                    onChange={(event) => setApiKey(event.target.value)}
                    placeholder="Enter your virtual API key"
                    autoComplete="off"
                    style={{ ...fieldStyle, flex: '1', minWidth: '220px' }}
                  />
                  <button
                    className="view-all"
                    onClick={() => fetchDashboardData()}
                    disabled={loading || !apiKey.trim()}
                  >
                    {loading ? 'Loading...' : 'Load Dashboard'}
                  </button>
                </div>
              </section>

              <section className="metrics-grid">
                {loading && <p>Loading Prism usage data...</p>}

                {usage && metrics.map((metric) => (
                  <div className="metric-card" key={metric.label}>
                    <div className="metric-top">
                      <span>{metric.label}</span>
                      <span className="metric-icon">{metric.icon}</span>
                    </div>

                    <h2>{metric.value}</h2>

                    <div className="metric-bottom">
                      {metric.description}
                    </div>
                  </div>
                ))}
              </section>

              <section className="charts-grid">
                <div className="panel traffic-panel">
                  <div className="panel-heading">
                    <div>
                      <h3>API Traffic</h3>
                      <p>Request volume over time</p>
                    </div>
                    <button className="select-button">Last 7 days⌄</button>
                  </div>

                  <div className="traffic-summary">
                    <strong>
                      {usage ? usage.totalRequests.toLocaleString() : '--'}
                    </strong>
                    <span>Monthly requests</span>
                  </div>

                  <div className="chart">
                    <div className="chart-grid">
                      <span>4k</span>
                      <span>3k</span>
                      <span>2k</span>
                      <span>1k</span>
                      <span>0</span>
                    </div>

                    <div className="chart-bars">
                      {traffic.map((height, index) => (
                        <div className="bar-column" key={index}>
                          <div
                            className={`bar ${index === 11 ? 'highlight-bar' : ''}`}
                            style={{ height: `${height}%` }}
                          ></div>
                        </div>
                      ))}
                    </div>
                  </div>

                  <div className="chart-labels">
                    <span>Mon</span>
                    <span>Tue</span>
                    <span>Wed</span>
                    <span>Thu</span>
                    <span>Fri</span>
                    <span>Sat</span>
                    <span>Sun</span>
                  </div>
                </div>

                <div className="panel model-panel">
                  <div className="panel-heading">
                    <div>
                      <h3>Model Usage</h3>
                      <p>Distribution by model</p>
                    </div>
                    <button className="more-button">•••</button>
                  </div>

                  <div className="model-total">
                    <strong>
                      {usage ? totalTokens.toLocaleString() : '--'}
                    </strong>
                    <span>Total tokens</span>
                  </div>

                  {usage && (
                    <div className="model-progress">
                      {(usage.modelUsage || []).map((model) => {
                        const percentage =
                          usage.totalRequests > 0
                            ? (model.totalRequests / usage.totalRequests) * 100
                            : 0

                        return (
                          <div className="model-legend" key={model.model}>
                            <div>
                              <span className="legend-dot green"></span>
                              <span>{model.model}</span>
                              <strong>{percentage.toFixed(1)}%</strong>
                            </div>
                          </div>
                        )
                      })}
                    </div>
                  )}

                  <div className="model-insight">
                    <span>✦</span>
                    Model distribution based on actual recorded requests.
                  </div>
                </div>
              </section>
              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Recent Requests</h3>
                    <p>Live request records from Prism database</p>
                  </div>

                  <button
                    className="view-all"
                    onClick={() => setActivePage('Request Logs')}
                  >
                    View all requests →
                  </button>
                </div>

                {renderRequestTable(logs.slice(0, 5))}
              </section>

              <footer className="footer">
                <span>PRISM AI GATEWAY</span>
                <span>Built for intelligent AI infrastructure.</span>
              </footer>
            </>
          )}

          {activePage === 'Request Logs' && (
            <section className="panel requests-panel">
              <div className="panel-heading">
                <div>
                  <h3>All Requests</h3>
                  <p>
                    Request records retrieved from the Prism database
                  </p>
                </div>

                <span>{logs.length} records</span>
              </div>

              {renderRequestTable(logs)}
            </section>
          )}
{activePage === 'Usage' && (
  <>
    <section className="metrics-grid">
      <div className="metric-card">
        <div className="metric-top">
          <span>Cache Hits</span>
        </div>
        <h2>{loading ? '...' : Number(usage?.cacheHits || 0).toLocaleString()}</h2>
        <div className="metric-bottom">Requests served from cache</div>
      </div>

      <div className="metric-card">
        <div className="metric-top">
          <span>Cache Misses</span>
        </div>
        <h2>{loading ? '...' : Number(usage?.cacheMisses || 0).toLocaleString()}</h2>
        <div className="metric-bottom">Requests served by providers</div>
      </div>

      <div className="metric-card">
        <div className="metric-top">
          <span>Cache Hit Rate</span>
        </div>
        <h2>{loading ? '...' : `${Number(usage?.cacheHitRate || 0).toFixed(2)}%`}</h2>
        <div className="metric-bottom">Percentage of cached requests</div>
      </div>
    </section>

<section className="panel requests-panel">
  <div className="panel-heading">
    <div>
      <h3>Usage by API Key</h3>
      <p>Monthly usage for the authenticated API key</p>
    </div>
  </div>

  <div className="table-wrapper">
    <table>
      <thead>
        <tr>
          <th>KEY ID</th>
          <th>KEY NAME</th>
          <th>REQUESTS</th>
          <th>INPUT TOKENS</th>
          <th>OUTPUT TOKENS</th>
          <th>TOTAL COST</th>
        </tr>
      </thead>
      <tbody>
        {loading ? (
          <tr>
            <td colSpan="6">Loading API key usage...</td>
          </tr>
        ) : (
          <tr>
            <td>{usage?.virtualKeyId ?? '-'}</td>
            <td>{usage?.virtualKeyName || '-'}</td>
            <td>{Number(usage?.totalRequests || 0).toLocaleString()}</td>
            <td>{Number(usage?.totalInputTokens || 0).toLocaleString()}</td>
            <td>{Number(usage?.totalOutputTokens || 0).toLocaleString()}</td>
            <td className="cost-cell">
              ${Number(usage?.totalCostUsd || 0).toFixed(6)}
            </td>
          </tr>
        )}
      </tbody>
    </table>
  </div>
</section>
    <section className="metrics-grid">
      {[
        {
          label: 'Total Requests',
          value: Number(usage?.totalRequests || 0).toLocaleString(),
          description: 'Requests this month',
        },
        {
          label: 'Input Tokens',
          value: Number(usage?.totalInputTokens || 0).toLocaleString(),
          description: 'Total input tokens',
        },
        {
          label: 'Output Tokens',
          value: Number(usage?.totalOutputTokens || 0).toLocaleString(),
          description: 'Total output tokens',
        },
        {
          label: 'Total Spend',
          value: `$${Number(usage?.totalCostUsd || 0).toFixed(6)}`,
          description: 'Current month spending',
        },
      ].map((item) => (
        <div className="metric-card" key={item.label}>
          <div className="metric-top">
            <span>{item.label}</span>
          </div>
          <h2>{loading ? '...' : item.value}</h2>
          <div className="metric-bottom">{item.description}</div>
        </div>
      ))}
    </section>

    <section className="panel requests-panel">
      <div className="panel-heading">
        <div>
          <h3>Usage by Model</h3>
          <p>Monthly usage breakdown for each model</p>
        </div>
      </div>

      <div className="table-wrapper">
        <table>
          <thead>
            <tr>
              <th>MODEL</th>
              <th>REQUESTS</th>
              <th>INPUT TOKENS</th>
              <th>OUTPUT TOKENS</th>
              <th>TOTAL COST</th>
            </tr>
          </thead>
          <tbody>
            {loading && (
              <tr>
                <td colSpan="5">Loading usage data...</td>
              </tr>
            )}

            {!loading && (usage?.modelUsage || []).length === 0 && (
              <tr>
                <td colSpan="5">No model usage records found.</td>
              </tr>
            )}

            {!loading && (usage?.modelUsage || []).map((model) => (
              <tr key={model.model}>
                <td>{model.model}</td>
                <td>{Number(model.totalRequests || 0).toLocaleString()}</td>
                <td>{Number(model.totalInputTokens || 0).toLocaleString()}</td>
                <td>{Number(model.totalOutputTokens || 0).toLocaleString()}</td>
                <td className="cost-cell">
                  ${Number(model.totalCostUsd || 0).toFixed(6)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>

    <section className="metrics-grid">
      <div className="metric-card">
        <div className="metric-top">
          <span>Monthly Budget</span>
        </div>
        <h2>${Number(usage?.monthlyBudgetUsd || 0).toFixed(6)}</h2>
        <div className="metric-bottom">Configured monthly budget</div>
      </div>

      <div className="metric-card">
        <div className="metric-top">
          <span>Remaining Budget</span>
        </div>
        <h2>${Number(usage?.remainingBudgetUsd || 0).toFixed(6)}</h2>
        <div className="metric-bottom">Available budget this month</div>
      </div>
    </section>
  </>
)}


          {activePage === 'Models' && (
            <>
              <section className="metrics-grid">
                <div className="metric-card">
                  <div className="metric-top"><span>Model aliases</span><span className="metric-icon">◈</span></div>
                  <h2>3</h2>
                  <div className="metric-bottom">fast, smart and auto</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Configured models</span><span className="metric-icon">▦</span></div>
                  <h2>4</h2>
                  <div className="metric-bottom">Two Alpha and two Beta models</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Primary providers</span><span className="metric-icon">⬡</span></div>
                  <h2>2</h2>
                  <div className="metric-bottom">Mock Provider A and B</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Fallback configured</span><span className="metric-icon">↻</span></div>
                  <h2>2</h2>
                  <div className="metric-bottom">Alpha models fall back to Beta</div>
                </div>
              </section>

              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Model aliases and routing</h3>
                    <p>Public model names accepted by the Prism Gateway</p>
                  </div>
                </div>
                <div className="table-wrapper">
                  <table>
                    <thead><tr><th>ALIAS</th><th>RESOLVED MODEL</th><th>ROUTING BEHAVIOUR</th></tr></thead>
                    <tbody>
                      <tr><td><strong>fast</strong></td><td>alpha-small</td><td>Routes directly to the fast model tier</td></tr>
                      <tr><td><strong>smart</strong></td><td>alpha-large</td><td>Routes directly to the smart model tier</td></tr>
                      <tr><td><strong>auto</strong></td><td>alpha-small or alpha-large</td><td>Uses the prompt complexity classifier to select a tier</td></tr>
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Configured models and pricing</h3>
                    <p>USD per 1 million tokens, from data/model_pricing.json</p>
                  </div>
                </div>
                <div className="table-wrapper">
                  <table>
                    <thead><tr><th>MODEL</th><th>PRIMARY PROVIDER</th><th>INPUT / 1M TOKENS</th><th>OUTPUT / 1M TOKENS</th><th>FALLBACK</th></tr></thead>
                    <tbody>
                      <tr><td><strong>alpha-small</strong></td><td>mock-provider-a</td><td>$0.15</td><td>$0.60</td><td>mock-provider-b</td></tr>
                      <tr><td><strong>alpha-large</strong></td><td>mock-provider-a</td><td>$3.00</td><td>$15.00</td><td>mock-provider-b</td></tr>
                      <tr><td><strong>beta-small</strong></td><td>mock-provider-b</td><td>$0.10</td><td>$0.40</td><td>Not configured</td></tr>
                      <tr><td><strong>beta-large</strong></td><td>mock-provider-b</td><td>$2.50</td><td>$10.00</td><td>Not configured</td></tr>
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="panel requests-panel" style={{ padding: '20px' }}>
                <div className="panel-heading">
                  <div>
                    <h3>How automatic routing works</h3>
                    <p>Prism evaluates prompt complexity and selects a model tier.</p>
                  </div>
                </div>
                <div className="metrics-grid">
                  <div className="metric-card">
                    <div className="metric-top"><span>Fast tier</span></div>
                    <h2>alpha-small</h2>
                    <div className="metric-bottom">For straightforward questions and lighter tasks.</div>
                  </div>
                  <div className="metric-card">
                    <div className="metric-top"><span>Smart tier</span></div>
                    <h2>alpha-large</h2>
                    <div className="metric-bottom">For complex reasoning, architecture and demanding tasks.</div>
                  </div>
                </div>
                <p className="model-insight" style={{ marginTop: '16px' }}>
                  <span>✦</span> If an Alpha provider call fails, the gateway is configured to try the corresponding Beta provider model. The pricing shown is the configured mock-provider accounting price, not a live third-party quote.
                </p>
              </section>
            </>
          )}

          {activePage === 'Providers' && (
            <>
              <section className="metrics-grid">
                <div className="metric-card">
                  <div className="metric-top"><span>Configured providers</span><span className="metric-icon">⬡</span></div>
                  <h2>2</h2>
                  <div className="metric-bottom">Two mock provider integrations</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Configured models</span><span className="metric-icon">▦</span></div>
                  <h2>4</h2>
                  <div className="metric-bottom">Two model tiers per provider</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Fallback routes</span><span className="metric-icon">↻</span></div>
                  <h2>2</h2>
                  <div className="metric-bottom">Alpha model routes can fall back to Beta</div>
                </div>
              </section>

              <section className="panel requests-panel" style={{ padding: '20px' }}>
                <div className="panel-heading">
                  <div>
                    <h3>Provider configuration</h3>
                    <p>Provider endpoints and model assignments from your gateway configuration.</p>
                  </div>
                </div>
                <div className="metrics-grid">
                  <div className="metric-card">
                    <div className="metric-top"><span>Mock Provider A</span><span className="status-dot" /></div>
                    <h2 style={{ fontSize: '20px' }}>mock-provider-a</h2>
                    <p className="metric-bottom">Base URL: http://localhost:9001</p>
                    <p className="metric-bottom">Configured models: alpha-small, alpha-large</p>
                    <p className="metric-bottom">Fallback target: Mock Provider B</p>
                    <span className="status-badge">Configured in gateway</span>
                  </div>
                  <div className="metric-card">
                    <div className="metric-top"><span>Mock Provider B</span><span className="status-dot" /></div>
                    <h2 style={{ fontSize: '20px' }}>mock-provider-b</h2>
                    <p className="metric-bottom">Base URL: http://localhost:9002</p>
                    <p className="metric-bottom">Configured models: beta-small, beta-large</p>
                    <p className="metric-bottom">Fallback role: backup for Alpha models</p>
                    <span className="status-badge">Configured in gateway</span>
                  </div>
                </div>
              </section>

              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Provider model mapping</h3>
                    <p>Primary provider assignments and configured failover behaviour.</p>
                  </div>
                </div>
                <div className="table-wrapper">
                  <table>
                    <thead><tr><th>MODEL</th><th>PRIMARY PROVIDER</th><th>PRIMARY ENDPOINT</th><th>FALLBACK PROVIDER</th><th>FALLBACK ENDPOINT</th></tr></thead>
                    <tbody>
                      <tr><td><strong>alpha-small</strong></td><td>mock-provider-a</td><td>localhost:9001</td><td>mock-provider-b</td><td>localhost:9002</td></tr>
                      <tr><td><strong>alpha-large</strong></td><td>mock-provider-a</td><td>localhost:9001</td><td>mock-provider-b</td><td>localhost:9002</td></tr>
                      <tr><td><strong>beta-small</strong></td><td>mock-provider-b</td><td>localhost:9002</td><td>Not configured</td><td>—</td></tr>
                      <tr><td><strong>beta-large</strong></td><td>mock-provider-b</td><td>localhost:9002</td><td>Not configured</td><td>—</td></tr>
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="panel requests-panel" style={{ padding: '20px' }}>
                <div className="panel-heading">
                  <div>
                    <h3>Failover behaviour</h3>
                    <p>How Prism responds when the primary Alpha provider cannot serve a request.</p>
                  </div>
                </div>
                <div className="model-insight">
                  <span>✦</span> If Mock Provider A fails for an Alpha model, Prism is configured to retry through the corresponding Beta provider model. Your previous failover test confirmed a successful response from mock-provider-b with the fallback header set.
                </div>
                <p className="metric-bottom" style={{ marginTop: '14px' }}>
                  This page displays configured endpoints and routing. It does not perform live provider health probes; “Configured” does not mean the provider is currently reachable.
                </p>
              </section>
            </>
          )}

          {activePage === 'Settings' && (
            <>
              <section className="metrics-grid">
                <div className="metric-card">
                  <div className="metric-top"><span>Gateway</span><span className="metric-icon">◉</span></div>
                  <h2 style={{ fontSize: '20px' }}>Prism Gateway</h2>
                  <div className="metric-bottom">{apiUrl}</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Provider timeout</span><span className="metric-icon">◷</span></div>
                  <h2>30 sec</h2>
                  <div className="metric-bottom">Configured request timeout</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Semantic cache TTL</span><span className="metric-icon">◈</span></div>
                  <h2>24 hours</h2>
                  <div className="metric-bottom">Configured cache entry lifetime</div>
                </div>
                <div className="metric-card">
                  <div className="metric-top"><span>Embedding model</span><span className="metric-icon">✧</span></div>
                  <h2 style={{ fontSize: '20px' }}>nomic-embed-text</h2>
                  <div className="metric-bottom">Ollama embedding configuration</div>
                </div>
              </section>

              <section className="panel requests-panel" style={{ padding: '20px' }}>
                <div className="panel-heading">
                  <div>
                    <h3>Gateway configuration</h3>
                    <p>Runtime settings currently defined in the gateway application configuration.</p>
                  </div>
                </div>
                <div className="table-wrapper">
                  <table>
                    <thead><tr><th>SETTING</th><th>CONFIGURED VALUE</th><th>DESCRIPTION</th></tr></thead>
                    <tbody>
                      <tr><td><strong>Application</strong></td><td>gateway</td><td>Spring Boot Prism API service</td></tr>
                      <tr><td><strong>Gateway URL</strong></td><td>{apiUrl}</td><td>Dashboard API base URL</td></tr>
                      <tr><td><strong>Server port</strong></td><td>8080 (default)</td><td>Can be overridden with SERVER_PORT</td></tr>
                      <tr><td><strong>Provider timeout</strong></td><td>30 seconds</td><td>Maximum configured provider request timeout</td></tr>
                      <tr><td><strong>Database</strong></td><td>MySQL · prism</td><td>Persistent gateway data store</td></tr>
                      <tr><td><strong>Hibernate schema</strong></td><td>ddl-auto: none</td><td>Schema is managed outside automatic Hibernate DDL</td></tr>
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Semantic cache and embeddings</h3>
                    <p>Configuration used for semantic similarity matching and cache retention.</p>
                  </div>
                </div>
                <div className="table-wrapper">
                  <table>
                    <thead><tr><th>SETTING</th><th>VALUE</th><th>DETAIL</th></tr></thead>
                    <tbody>
                      <tr><td><strong>Cache TTL</strong></td><td>24 hours</td><td>Configured by PRISM_CACHE_TTL_HOURS</td></tr>
                      <tr><td><strong>Embedding provider</strong></td><td>Ollama</td><td>Local embedding service</td></tr>
                      <tr><td><strong>Embedding endpoint</strong></td><td>http://localhost:11434</td><td>Can be overridden with OLLAMA_BASE_URL</td></tr>
                      <tr><td><strong>Embedding model</strong></td><td>nomic-embed-text</td><td>Can be overridden with OLLAMA_EMBEDDING_MODEL</td></tr>
                      <tr><td><strong>Embedding timeout</strong></td><td>2 seconds</td><td>Configured by OLLAMA_TIMEOUT_SECONDS</td></tr>
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Routing and provider defaults</h3>
                    <p>Default aliases and provider endpoints configured for this Prism instance.</p>
                  </div>
                </div>
                <div className="table-wrapper">
                  <table>
                    <thead><tr><th>SETTING</th><th>VALUE</th></tr></thead>
                    <tbody>
                      <tr><td><strong>fast alias</strong></td><td>alpha-small</td></tr>
                      <tr><td><strong>smart alias</strong></td><td>alpha-large</td></tr>
                      <tr><td><strong>Provider A</strong></td><td>http://localhost:9001</td></tr>
                      <tr><td><strong>Provider B</strong></td><td>http://localhost:9002</td></tr>
                      <tr><td><strong>Fallback</strong></td><td>Alpha models → corresponding Beta provider models</td></tr>
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="panel requests-panel" style={{ padding: '20px' }}>
                <div className="panel-heading">
                  <div>
                    <h3>Security and administration</h3>
                    <p>How administrative access and application secrets are handled.</p>
                  </div>
                </div>
                <div className="model-insight">
                  <span>✦</span> API key management is protected by the gateway admin token. The dashboard keeps the token in page memory only; it is not stored in the Vite .env.local file.
                </div>
                <ul style={{ paddingLeft: '22px', lineHeight: '1.9', marginTop: '14px' }}>
                  <li>Customer API requests use virtual-key bearer authentication.</li>
                  <li>Administrative API requests use the X-Admin-Token header.</li>
                  <li>Virtual key secrets are returned only when a key is created; the database stores a hash.</li>
                  <li>Provider credentials and database passwords should be supplied through server-side environment variables, never VITE_ variables.</li>
                </ul>
                <p className="metric-bottom" style={{ marginTop: '12px' }}>
                  These are informational settings. Change runtime values in the gateway environment or application.properties, then restart the gateway. This dashboard page does not modify server configuration.
                </p>
              </section>
            </>
          )}

          {activePage === 'API Keys' && (
            <>
              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Admin authentication</h3>
                    <p>Enter the admin token configured on your Prism Gateway. It is kept only in this page's memory and is not saved in .env.local.</p>
                  </div>
                </div>
                <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', padding: '16px' }}>
                  <input
                    type="password"
                    value={adminToken}
                    onChange={(event) => setAdminToken(event.target.value)}
                    placeholder="Enter Prism admin token"
                    autoComplete="off"
                    style={{ flex: '1', minWidth: '260px', padding: '12px', border: '1px solid #d7dce3', borderRadius: '8px' }}
                  />
                  <button className="view-all" onClick={() => loadVirtualKeys()} disabled={keysLoading || !adminToken.trim()}>
                    {keysLoading ? 'Loading...' : 'Load API Keys'}
                  </button>
                </div>
              </section>

              {keysError && <p className="error-message">{keysError}</p>}
              {keysMessage && <p style={{ padding: '12px', color: '#16794b' }}>{keysMessage}</p>}

              {newSecret && (
                <section className="panel requests-panel" style={{ padding: '18px' }}>
                  <h3>New API key secret – copy it now</h3>
                  <p>This is the only time the plaintext secret will be displayed.</p>
                  <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginTop: '12px' }}>
                    <input readOnly value={newSecret} style={{ flex: '1', minWidth: '260px', padding: '12px' }} />
                    <button className="view-all" onClick={copySecret}>Copy secret</button>
                    <button className="view-all" onClick={() => setNewSecret('')}>Hide secret</button>
                  </div>
                </section>
              )}

              <section className="panel requests-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Virtual API Keys</h3>
                    <p>{virtualKeys.length} keys returned by the admin API</p>
                  </div>
                  <button className="view-all" onClick={() => setShowCreateKey((value) => !value)} disabled={!adminToken.trim()}>
                    {showCreateKey ? 'Close form' : '+ Create API Key'}
                  </button>
                </div>

                {showCreateKey && (
                  <form onSubmit={createVirtualKey} style={{ padding: '18px', display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '12px' }}>
                    <label>Key name<input required maxLength="100" value={newKey.name} onChange={(e) => setNewKey({ ...newKey, name: e.target.value })} placeholder="e.g. dashboard-demo-key" style={fieldStyle} /></label>
                    <label>Monthly budget (USD)<input required type="number" min="0.000001" step="any" value={newKey.monthlyBudgetUsd} onChange={(e) => setNewKey({ ...newKey, monthlyBudgetUsd: e.target.value })} style={fieldStyle} /></label>
                    <label>Requests per minute<input required type="number" min="1" value={newKey.rpmLimit} onChange={(e) => setNewKey({ ...newKey, rpmLimit: e.target.value })} style={fieldStyle} /></label>
                    <label>Tokens per minute<input required type="number" min="1" value={newKey.tpmLimit} onChange={(e) => setNewKey({ ...newKey, tpmLimit: e.target.value })} style={fieldStyle} /></label>
                    <label>Cache threshold<input type="number" min="0" max="1" step="0.01" value={newKey.cacheThreshold} onChange={(e) => setNewKey({ ...newKey, cacheThreshold: e.target.value })} style={fieldStyle} /></label>
                    <label>Allowed models (comma separated)<input value={newKey.allowedModels} onChange={(e) => setNewKey({ ...newKey, allowedModels: e.target.value })} style={fieldStyle} /></label>
                    <label style={{ display: 'flex', alignItems: 'center', gap: '8px' }}><input type="checkbox" checked={newKey.cacheEnabled} onChange={(e) => setNewKey({ ...newKey, cacheEnabled: e.target.checked })} /> Enable semantic cache</label>
                    <div style={{ display: 'flex', alignItems: 'end' }}><button className="view-all" type="submit" disabled={creatingKey || !adminToken.trim()}>{creatingKey ? 'Creating...' : 'Create key'}</button></div>
                  </form>
                )}

                <div className="table-wrapper">
                  <table>
                    <thead><tr><th>ID</th><th>NAME</th><th>ALLOWED MODELS</th><th>BUDGET</th><th>RPM</th><th>TPM</th><th>CACHE</th><th>STATUS</th><th>ACTION</th></tr></thead>
                    <tbody>
                      {keysLoading && <tr><td colSpan="9">Loading API keys...</td></tr>}
                      {!keysLoading && virtualKeys.length === 0 && <tr><td colSpan="9">No API keys loaded. Enter your admin token and select Load API Keys.</td></tr>}
                      {!keysLoading && virtualKeys.map((key) => (
                        <tr key={key.id}>
                          <td>{key.id}</td><td>{key.name}</td>
                          <td>{Array.isArray(key.allowedModels) ? key.allowedModels.join(', ') : '—'}</td>
                          <td>${Number(key.monthlyBudgetUsd || 0).toFixed(2)}</td>
                          <td>{key.rpmLimit ?? '—'}</td><td>{key.tpmLimit ?? '—'}</td>
                          <td>{key.cacheEnabled ? `Enabled (${Number(key.cacheThreshold || 0).toFixed(2)})` : 'Disabled'}</td>
                          <td>{key.active ? 'Active' : 'Inactive'}</td>
                          <td>{key.active ? <button className="view-all" onClick={() => deactivateVirtualKey(key.id)}>Deactivate</button> : '—'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>
            </>
          )}

        </div>
      </main>
    </div>
  )
}

export default App