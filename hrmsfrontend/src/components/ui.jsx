import { label } from '../utils.js';

export function PageHeader({ title, subtitle, children }) {
  return (
    <header className="page-head">
      <div>
        <h1>{title}</h1>
        {subtitle && <p className="muted">{subtitle}</p>}
      </div>
      <div className="actions">{children}</div>
    </header>
  );
}

export function Notice({ type = 'error', children }) {
  if (!children) return null;
  return <div className={`notice ${type}`} role={type === 'error' ? 'alert' : 'status'}>{children}</div>;
}

export function Modal({ title, onClose, children }) {
  return (
    <div className="overlay" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="modal" role="dialog" aria-modal="true" aria-label={title}>
        <div className="modal-head">
          <h2>{title}</h2>
          <button className="btn ghost" onClick={onClose} aria-label="Close">Close</button>
        </div>
        {children}
      </div>
    </div>
  );
}

// columns: [{ key, label, render?(row) }]. Without columns, every simple field of the first row is shown.
export function DataTable({ columns, rows, empty = 'Nothing here yet.' }) {
  if (!rows || rows.length === 0) return <div className="empty">{empty}</div>;
  const cols =
    columns ??
    Object.keys(rows[0])
      .filter((k) => k !== 'password' && typeof rows[0][k] !== 'object')
      .map((k) => ({ key: k, label: label(k) }));
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>{cols.map((c) => <th key={c.key}>{c.label}</th>)}</tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={r.id ?? i}>
              {cols.map((c) => <td key={c.key}>{c.render ? c.render(r) : String(r[c.key] ?? '—')}</td>)}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function KeyValue({ data }) {
  const entries = Object.entries(data || {}).filter(([k, v]) => k !== 'password' && typeof v !== 'object');
  return (
    <dl className="kv">
      {entries.map(([k, v]) => (
        <div key={k}>
          <dt>{label(k)}</dt>
          <dd>{String(v ?? '—')}</dd>
        </div>
      ))}
    </dl>
  );
}

export function Field({ label: text, children }) {
  return (
    <label className="field">
      <span>{text}</span>
      {children}
    </label>
  );
}
