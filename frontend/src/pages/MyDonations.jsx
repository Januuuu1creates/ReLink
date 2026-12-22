
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Heart, ArrowLeft, Package, MapPin,
  CalendarDays, RefreshCw
} from 'lucide-react';
import api from '../services/api';
import './MyDonations.css';

export default function MyDonations() {
  const [donations, setDonations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchDonations = async () => {
    setLoading(true);
    setError('');

    try {
      const response = await api.get('/donations/my');
      setDonations(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to load your donations. Please try again.'
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDonations();
  }, []);

  const formatDate = (date) => {
    if (!date) return 'Date unavailable';

    return new Date(date).toLocaleDateString('en-IN', {
      day: 'numeric',
      month: 'short',
      year: 'numeric'
    });
  };

  return (
    <div className="my-donations-page">
      <header className="my-donations-header">
        <Link to="/dashboard" className="my-donations-brand">
          <Heart size={25} /> ReLink
        </Link>

        <Link to="/dashboard" className="my-donations-back">
          <ArrowLeft size={17} /> Dashboard
        </Link>
      </header>

      <main className="my-donations-container">
        <div className="my-donations-heading">
          <p>YOUR GENEROSITY MATTERS</p>
          <h1>My Donations</h1>
          <span>Every item you share creates an opportunity for someone.</span>
        </div>

        <div className="my-donations-toolbar">
          <h2>
            Your listings ({donations.length})
          </h2>

          <button onClick={fetchDonations} disabled={loading}>
            <RefreshCw size={16} /> Refresh
          </button>
        </div>

        {loading ? (
          <div className="donations-message">
            Loading your donations...
          </div>
        ) : error ? (
          <div className="donations-message donations-error">
            {error}
          </div>
        ) : donations.length === 0 ? (
          <div className="donations-empty">
            <Package size={45} />
            <h2>No donations yet</h2>
            <p>Your shared resources will appear here.</p>
            <Link to="/donate">Create your first donation</Link>
          </div>
        ) : (
          <div className="my-donations-grid">
            {donations.map((donation) => (
              <article className="my-donation-card" key={donation.id}>
                <div className="my-donation-card-top">
                  <span className="my-donation-category">
                    {donation.category?.replaceAll('_', ' ')}
                  </span>
                  <span className={`donation-status status-${donation.status?.toLowerCase()}`}>
                    {donation.status?.replaceAll('_', ' ')}
                  </span>
                </div>

                <h3>{donation.title}</h3>
                <p className="my-donation-description">
                  {donation.description}
                </p>

                <div className="my-donation-details">
                  <span>
                    <Package size={16} />
                    {donation.quantity} {donation.unit}
                  </span>
                  <span>
                    <MapPin size={16} />
                    {donation.city}
                  </span>
                  <span>
                    <CalendarDays size={16} />
                    {formatDate(donation.createdAt)}
                  </span>
                </div>

                <div className="my-donation-condition">
                  Condition: {donation.condition}
                </div>
              </article>
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
