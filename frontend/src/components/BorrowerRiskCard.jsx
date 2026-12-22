import { formatMoney } from '../format.js'
import { useFetch } from '../hooks.js'
import { ErrorNote, Loading } from './ui.jsx'

/** The borrower's record with this lender. Everything shown is calculated by the server; this only displays it. */
export default function BorrowerRiskCard({ borrowerId, amount }) {
    const risk = useFetch(`/api/v1/borrowers/${borrowerId}/risk`)
    const r = risk.data
    const overLimit = r && r.suggestedLimit != null && Number(amount) > r.suggestedLimit

    return (
        <div className="card" aria-live="polite">
            <ErrorNote error={risk.error} onRetry={risk.reload} />
            {risk.loading && !r && <Loading rows={2} />}
            {r && (
                <>
                    <div className={r.tier === 'HIGH_RISK' ? 'notice error' : undefined}>
                        <strong>{r.label}</strong>
                    </div>
                    <ul style={{ margin: '8px 0 12px', paddingLeft: 18 }}>
                        {r.reasons.map((text) => (
                            <li key={text}>{text}</li>
                        ))}
                    </ul>
                    <dl className="kv">
                        <dt>Paid off on time</dt>
                        <dd>
                            {r.history.paidOffOnTime} of {r.history.paidOff}
                        </dd>
                        <dt>Open loans</dt>
                        <dd>{r.current.openLoans}</dd>
                        <dt>Owed now</dt>
                        <dd className="money">{formatMoney(r.current.owedNow)}</dd>
                        <dt>Suggested limit</dt>
                        <dd className="money">{r.suggestedLimit != null ? formatMoney(r.suggestedLimit) : 'None'}</dd>
                    </dl>
                    <p className="muted" style={{ marginTop: 8, fontSize: '0.8125rem' }}>
                        {r.limitNote}
                    </p>
                    {overLimit && (
                        <div className="notice error" role="alert">
                            This amount is above the suggested limit. You can still lend it; the decision is yours.
                        </div>
                    )}
                    <p className="muted" style={{ marginTop: 8, fontSize: '0.8125rem' }}>
                        Based only on this borrower’s record with you. It is a guide, not a decision.
                    </p>
                </>
            )}
        </div>
    )
}