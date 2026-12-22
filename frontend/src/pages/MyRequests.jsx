
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Heart, ArrowLeft, Plus, Clock,
  Package, MapPin, CalendarDays, AlertCircle
} from 'lucide-react';
import api from '../services/api';
import './MyRequests.css';

export default function MyRequests() {
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const fetchRequests = async () => {
      try {
        const response = await api.get('/requests/my');
        setRequests(response.data);
      } catch (err) {
        setError(
          err.response?.data?.message ||
          'Unable to load your requests.'
        );
      } finally {
        setLoading(false);
      }
    };

    fetchRequests();
  }, []);

  const formatDate = (date) => {
    if (!date) return 'Not specified';

    return new Date(`${date}T00:00:00`).toLocaleDateString(
      'en-IN',
      {
        day: 'numeric',
        month: 'short',
        year: 'numeric'
      }
    );
  };

  return (
    <div className="my-requests-page">
      <header className="my-requests-header">
        <Link to="/dashboard" className="my-requests-brand">
          <Heart size={25} />
          ReLink
        </Link>

        <Link to="/dashboard" className="my-requests-back">
          <ArrowLeft size={17} />
          Dashboard
        </Link>
      </header>

      <main className="my-requests-container">
        <div className="my-requests-heading">
          <div>
            <p>YOUR ORGANISATION</p>
            <h1>My Resource Requests</h1>
            <span>Track the resources your organisation needs.</span>
          </div>

          <Link
            to="/create-request"
            className="new-request-button"
          >
            <Plus size={18} />
            New Request
          </Link>
        </div>

        <div className="request-count">
          <Package size={20} />
          <span>
            {requests.length} request{requests.length !== 1 ? 's' : ''} created
          </span>
        </div>

        {loading && (
          <div className="my-requests-message">
            Loading your requests...
          </div>
        )}

        {error && (
          <div className="my-requests-error">
            <AlertCircle size={19} />
            {error}
          </div>
        )}

        {!loading && !error && requests.length === 0 && (
          <div className="empty-requests">
            <Package size={45} />
            <h2>No requests yet</h2>
            <p>
              Your organisation hasn't created any resource requests.
            </p>
            <Link to="/create-request">
              Create your first request
            </Link>
          </div>
        )}

        {!loading && !error && requests.length > 0 && (
          <div className="my-requests-grid">
            {requests.map((request) => (
              <article className="my-request-card" key={request.id}>
                <div className="my-request-card-top">
                  <span className={`request-status status-${request.status?.toLowerCase()}`}>
                    {request.status?.replaceAll('_', ' ')}
                  </span>

                  <span className={`request-urgency urgency-${request.urgency?.toLowerCase()}`}>
                    {request.urgency}
                  </span>
                </div>

                <h2>{request.title}</h2>
                <p className="my-request-description">
                  {request.description}
                </p>

                <div className="my-request-details">
                  <div>
                    <Package size={17} />
                    <span>
                      {request.quantity} {request.unit}
                    </span>
                  </div>

                  <div>
                    <MapPin size={17} />
                    <span>{request.city}</span>
                  </div>

                  <div>
                    <Clock size={17} />
                    <span>{request.category?.replaceAll('_', ' ')}</span>
                  </div>

                  <div>
                    <CalendarDays size={17} />
                    <span>Needed by: {formatDate(request.neededBy)}</span>
                  </div>
                </div>

                <div className="my-request-footer">
                  <span>Request #{request.id}</span>
                  <span>
                    Created: {formatDate(request.createdAt?.slice(0, 10))}
                  </span>
                </div>
              </article>
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
