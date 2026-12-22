
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Heart, ArrowLeft, Sparkles, Package,
  MapPin, Target, RefreshCw, AlertCircle,
  CheckCircle, HandHeart
} from 'lucide-react';
import api from '../services/api';
import './SmartMatches.css';

export default function SmartMatches() {
  const [matches, setMatches] = useState([]);
  const [quantities, setQuantities] = useState({});
  const [allocatedMatches, setAllocatedMatches] = useState([]);
  const [loading, setLoading] = useState(true);
  const [processingKey, setProcessingKey] = useState(null);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  const getMatchKey = (match) =>
    `${match.requestId}-${match.donationId}`;

  const fetchMatches = async () => {
    setLoading(true);
    setError('');
    setMessage('');

    try {
      const requestsResponse = await api.get('/requests/my');
      const requests = requestsResponse.data;

      const matchResponses = await Promise.all(
        requests.map(async (request) => {
          try {
            const response = await api.get(
              `/matches/request/${request.id}`
            );

            return response.data;
          } catch (err) {
            console.error(
              `Could not fetch matches for request ${request.id}`,
              err
            );
            return [];
          }
        })
      );

      const allMatches = matchResponses.flat();

      setMatches(allMatches);

      setQuantities((previous) => {
        const updated = { ...previous };

        allMatches.forEach((match) => {
          const key = getMatchKey(match);

          if (updated[key] === undefined) {
            updated[key] = Math.max(
              1,
              Number(match.suggestedFulfillableQuantity) || 1
            );
          }
        });

        return updated;
      });
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to load smart matches.'
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchMatches();
  }, []);

  const handleQuantityChange = (key, value) => {
    setQuantities((previous) => ({
      ...previous,
      [key]: value
    }));
  };

  const handleAllocate = async (match) => {
    const key = getMatchKey(match);
    const quantity = Number(quantities[key]);

    setError('');
    setMessage('');

    if (!Number.isInteger(quantity) || quantity < 1) {
      setError('Please enter a valid quantity of at least 1.');
      return;
    }

    const maximum = Math.min(
      Number(match.donationQuantity),
      Number(match.requestedQuantity)
    );

    if (quantity > maximum) {
      setError(`Quantity cannot exceed ${maximum}.`);
      return;
    }

    if (allocatedMatches.includes(key)) {
      setError('An allocation has already been submitted for this match.');
      return;
    }

    setProcessingKey(key);

    try {
      await api.post('/allocations', {
        donationId: match.donationId,
        requestId: match.requestId,
        allocatedQuantity: quantity
      });

      setAllocatedMatches((previous) => [...previous, key]);

      setMessage(
        `Allocation request submitted for ${match.donationTitle}. Waiting for donor approval.`
      );
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to create allocation. Please try again.'
      );
    } finally {
      setProcessingKey(null);
    }
  };

  return (
    <div className="smart-matches-page">
      <header className="smart-matches-header">
        <Link to="/dashboard" className="smart-matches-brand">
          <Heart size={25} />
          ReLink
        </Link>

        <Link to="/dashboard" className="smart-matches-back">
          <ArrowLeft size={17} />
          Dashboard
        </Link>
      </header>

      <main className="smart-matches-container">
        <div className="smart-matches-heading">
          <div>
            <p>INTELLIGENT RESOURCE DISCOVERY</p>

            <h1>
              <Sparkles size={30} />
              Smart Matches
            </h1>

            <span>
              Discover donations that match your organisation's needs.
            </span>
          </div>

          <button
            className="refresh-matches-button"
            onClick={fetchMatches}
            disabled={loading || processingKey !== null}
          >
            <RefreshCw size={17} />
            Refresh
          </button>
        </div>

        <div className="matches-summary">
          <Target size={21} />
          <span>
            {matches.length} matching opportunity
            {matches.length !== 1 ? 'ies' : ''}
          </span>
        </div>

        {message && (
          <div className="matches-success">
            <CheckCircle size={19} />
            {message}
          </div>
        )}

        {error && (
          <div className="matches-error">
            <AlertCircle size={19} />
            {error}
          </div>
        )}

        {loading && (
          <div className="matches-message">
            Finding the best resources for your requests...
          </div>
        )}

        {!loading && !error && matches.length === 0 && (
          <div className="no-matches">
            <Package size={48} />
            <h2>No matches found yet</h2>

            <p>
              We'll show compatible donations here when resources
              matching your requests become available.
            </p>

            <Link to="/find-resources">
              Explore available resources
            </Link>
          </div>
        )}

        {!loading && matches.length > 0 && (
          <div className="smart-matches-grid">
            {matches.map((match, index) => {
              const key = getMatchKey(match);
              const isAllocated = allocatedMatches.includes(key);
              const isProcessing = processingKey === key;

              const maximum = Math.min(
                Number(match.donationQuantity) || 0,
                Number(match.requestedQuantity) || 0
              );

              return (
                <article
                  className="smart-match-card"
                  key={`${key}-${index}`}
                >
                  <div className="match-card-top">
                    <span className="match-label">
                      <Sparkles size={14} />
                      Recommended Match
                    </span>

                    <span className="match-score">
                      {match.matchScore}% Match
                    </span>
                  </div>

                  <h2>{match.donationTitle}</h2>

                  <div className="match-pair">
                    <div>
                      <span>YOUR REQUEST</span>
                      <strong>{match.requestTitle}</strong>
                    </div>

                    <div>
                      <span>AVAILABLE DONATION</span>
                      <strong>{match.donationTitle}</strong>
                    </div>
                  </div>

                  <div className="match-quantity-grid">
                    <div>
                      <Package size={18} />
                      <span>Available</span>
                      <strong>{match.donationQuantity}</strong>
                    </div>

                    <div>
                      <Target size={18} />
                      <span>Requested</span>
                      <strong>{match.requestedQuantity}</strong>
                    </div>

                    <div>
                      <Sparkles size={18} />
                      <span>Suggested</span>
                      <strong>{match.suggestedFulfillableQuantity}</strong>
                    </div>
                  </div>

                  <div className="match-location">
                    <MapPin size={17} />

                    <span>
                      Donation: {match.donationCity || 'Not specified'}
                    </span>

                    <span>
                      Request: {match.requestCity || 'Not specified'}
                    </span>
                  </div>

                  <div className="matching-reasons">
                    <h3>Why this match?</h3>

                    {(match.matchingReasons || []).map((reason, i) => (
                      <div key={i} className="matching-reason">
                        <span>✓</span>
                        {reason}
                      </div>
                    ))}
                  </div>

                  <div className="match-card-footer">
                    <span>
                      Urgency: {match.urgency}
                    </span>

                    <span>
                      Request #{match.requestId}
                    </span>
                  </div>

                  <div className="allocation-create-section">
                    <label>
                      Quantity to allocate
                    </label>

                    <input
                      type="number"
                      min="1"
                      max={maximum}
                      value={quantities[key] ?? 1}
                      onChange={(e) =>
                        handleQuantityChange(key, e.target.value)
                      }
                      disabled={isAllocated || isProcessing}
                    />

                    <button
                      className="allocate-resource-button"
                      onClick={() => handleAllocate(match)}
                      disabled={isAllocated || isProcessing || maximum < 1}
                    >
                      {isAllocated ? (
                        <>
                          <CheckCircle size={18} />
                          Allocation Submitted
                        </>
                      ) : isProcessing ? (
                        'Submitting...'
                      ) : (
                        <>
                          <HandHeart size={18} />
                          Allocate Resources
                        </>
                      )}
                    </button>

                    {isAllocated && (
                      <p className="allocation-pending-note">
                        Waiting for donor approval.
                      </p>
                    )}
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </main>
    </div>
  );
}
