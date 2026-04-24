import { useEffect, useMemo, useState } from "react";
import { fetchLeaderboard, submitLeaderboard } from "./api";
import "./styles.css";

const POLL_COUNT = 10;
const DELAY_PER_POLL_SECONDS = 5;
const ESTIMATED_FETCH_SECONDS = POLL_COUNT * DELAY_PER_POLL_SECONDS;

function App() {
  const [leaderboardData, setLeaderboardData] = useState(null);
  const [isFetching, setIsFetching] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [statusMessage, setStatusMessage] = useState("");
  const [errorMessage, setErrorMessage] = useState("");
  const [secondsRemaining, setSecondsRemaining] = useState(0);

  useEffect(() => {
    if (!isFetching) {
      setSecondsRemaining(0);
      return;
    }

    setSecondsRemaining(ESTIMATED_FETCH_SECONDS);

    const timer = window.setInterval(() => {
      setSecondsRemaining((currentValue) => {
        if (currentValue <= 1) {
          window.clearInterval(timer);
          return 0;
        }

        return currentValue - 1;
      });
    }, 1000);

    return () => window.clearInterval(timer);
  }, [isFetching]);

  const leaderboardEntries = leaderboardData?.leaderboard ?? [];
  const topPerformer = leaderboardEntries[0] ?? null;
  const hasLeaderboard = leaderboardEntries.length > 0;

  const summaryLabel = useMemo(() => {
    if (!hasLeaderboard) {
      return "No leaderboard loaded yet";
    }

    return `${leaderboardEntries.length} participants ranked`;
  }, [hasLeaderboard, leaderboardEntries.length]);

  const getReadableErrorMessage = (error, fallbackMessage) => {
    const responsePayload = error.response?.data;

    if (responsePayload?.errorType === "UPSTREAM_API_ERROR") {
      const upstreamStatus = responsePayload.upstreamStatus;
      if (upstreamStatus) {
        return `${responsePayload.message} Upstream status: ${upstreamStatus}.`;
      }
    }

    return responsePayload?.message || fallbackMessage;
  };

  const handleFetchLeaderboard = async () => {
    setIsFetching(true);
    setErrorMessage("");
    setStatusMessage("Pulling quiz events from the upstream feed. This run takes just under a minute because each poll has a fixed five-second gap.");

    try {
      const data = await fetchLeaderboard();
      setLeaderboardData(data);
      setStatusMessage("Leaderboard refreshed. Scores are sorted and duplicate round entries were ignored.");
    } catch (error) {
      const nextMessage = getReadableErrorMessage(error, "Unable to fetch leaderboard right now.");
      setErrorMessage(nextMessage);
      setStatusMessage("");
    } finally {
      setIsFetching(false);
    }
  };

  const handleSubmitLeaderboard = async () => {
    if (!leaderboardData) {
      setErrorMessage("Fetch the leaderboard before submitting it.");
      return;
    }

    setIsSubmitting(true);
    setErrorMessage("");
    setStatusMessage("Sending the current standings to the validator API...");

    try {
      const response = await submitLeaderboard(leaderboardData);
      const message = response.message || response.status || "Leaderboard submitted successfully.";
      setStatusMessage(typeof message === "string" ? message : JSON.stringify(response));
    } catch (error) {
      const nextMessage = getReadableErrorMessage(error, "Submission failed.");
      setErrorMessage(nextMessage);
      setStatusMessage("");
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="app-shell">
      <section className="hero-card">
        <div className="eyebrow">Live Quiz Console</div>
        <h1>Fetch the raw rounds, clean out duplicates, and lock the final table when you are ready.</h1>
        <p className="hero-copy">
          This dashboard stays intentionally simple: one action to build the leaderboard, one action
          to submit it, and just enough context to see who is leading without digging through logs.
        </p>

        <div className="hero-grid">
          <div className="action-panel">
            <div className="action-row">
              <button className="primary-button" onClick={handleFetchLeaderboard} disabled={isFetching || isSubmitting}>
                {isFetching ? "Fetching..." : "Fetch Leaderboard"}
              </button>
              <button className="secondary-button" onClick={handleSubmitLeaderboard} disabled={isFetching || isSubmitting || !leaderboardData}>
                {isSubmitting ? "Submitting..." : "Submit"}
              </button>
            </div>

            {(isFetching || isSubmitting) && (
              <div className="loading-panel">
                <div className="spinner" />
                <div>
                  <strong>{isFetching ? "Polling in progress" : "Submission in progress"}</strong>
                  <span>{isFetching ? ` About ${secondsRemaining}s remaining.` : " Waiting for the validator response."}</span>
                </div>
              </div>
            )}

            {statusMessage && <p className="status-message success">{statusMessage}</p>}
            {errorMessage && <p className="status-message error">{errorMessage}</p>}
          </div>

          <aside className="snapshot-card">
            <div className="snapshot-label">Current Snapshot</div>
            <div className="snapshot-stat">
              <span className="snapshot-value">{leaderboardData?.totalScore ?? 0}</span>
              <span className="snapshot-caption">total score accumulated</span>
            </div>
            <div className="snapshot-stat">
              <span className="snapshot-value">{summaryLabel}</span>
              <span className="snapshot-caption">table status</span>
            </div>
            <div className="snapshot-footnote">
              {topPerformer
                ? `Top performer right now: ${topPerformer.participant} with ${topPerformer.totalScore} points.`
                : "Once you fetch the feed, the table summary shows up here."}
            </div>
          </aside>
        </div>
      </section>

      <section className="leaderboard-card">
        <div className="section-header">
          <div>
            <h2>Leaderboard</h2>
            <p className="section-copy">Scores are ranked highest first. Ties fall back to participant name for a stable order.</p>
          </div>
          <div className="total-score">
            Total Score: <strong>{leaderboardData?.totalScore ?? 0}</strong>
          </div>
        </div>

        <div className="table-wrapper">
          <table>
            <thead>
              <tr>
                <th>Rank</th>
                <th>Participant</th>
                <th>Score</th>
              </tr>
            </thead>
            <tbody>
              {leaderboardData?.leaderboard?.length ? (
                leaderboardData.leaderboard.map((entry, index) => (
                  <tr key={`${entry.participant}-${index}`}>
                    <td>{index + 1}</td>
                    <td>{entry.participant}</td>
                    <td>{entry.totalScore}</td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan="3" className="empty-state">
                    Run a fetch to build the leaderboard from the quiz feed.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </main>
  );
}

export default App;
