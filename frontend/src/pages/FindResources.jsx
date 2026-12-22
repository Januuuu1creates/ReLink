import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Heart, ArrowLeft, Search, MapPin,
  Package, RefreshCw
} from 'lucide-react';
import api from '../services/api';
import './FindResources.css';

export default function FindResources() {
  const [donations, setDonations] = useState([]);
  const [category, setCategory] = useState('');
  const [city, setCity] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchDonations = async () => {
    setLoading(true);
    setError('');

    try {
      const params = {};
      if (category) params.category = category;
      if (city.trim()) params.city = city.trim();

      const response = await api.get('/donations', { params });
      setDonations(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to load resources. Please try again.'
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDonations();
  }, []);

  const handleSearch = (event) => {
    event.preventDefault();
    fetchDonations();
  };

  return (
    <div className="find-resources-page">
      <header className="find-resources-header">
        <Link to="/dashboard" className="find-resources-brand">
          <Heart size={25} /> ReLink
        </Link>

        <Link to="/dashboard" className="find-resources-back">
          <ArrowLeft size={17} /> Dashboard
        </Link>
      </header>

      <main className="find-resources-container">
        <section className="find-resources-heading">
          <p>RESOURCES FOR EVERY NEED</p>
          <h1>Find Resources</h1>
          <span>Discover available donations shared by generous people.</span>
        </section>

        <form className="resource-search" onSubmit={handleSearch}>
          <div className="resource-search-field">
            <label htmlFor="resource-category">Category</label>
            <select
              id="resource-category"
              value={category}
              onChange={(event) => setCategory(event.target.value)}
            >
              <option value="">All categories</option>
              <option value="BLANKETS">Blankets</option>
              <option value="WINTER_CLOTHES">Winter Clothes</option>
              <option value="JACKETS">Jackets</option>
              <option value="SHOES">Shoes</option>
              <option value="FOOD">Food</option>
              <option value="HYGIENE_KITS">Hygiene Kits</option>
              <option value="BOOKS">Books</option>
              <option value="OTHER">Other</option>
            </select>
          </div>

          <div className="resource-search-field">
            <label htmlFor="resource-city">City</label>
            <input
              id="resource-city"
              type="text"
              placeholder="Enter city"
              value={city}
              onChange={(event) => setCity(event.target.value)}
            />
          </div>

          <button type="submit">
            <Search size={17} /> Search
          </button>
        </form>

        <div className="resource-results-toolbar">
          <h2>Available Resources ({donations.length})</h2>
          <button onClick={fetchDonations} disabled={loading}>
            <RefreshCw size={16} /> Refresh
          </button>
        </div>

        {loading ? (
          <div className="resource-message">Loading resources...</div>
        ) : error ? (
          <div className="resource-message resource-error">{error}</div>
        ) : donations.length === 0 ? (
          <div className="resource-empty">
            <Package size={45} />
            <h2>No resources found</h2>
            <p>Try another category or city.</p>
          </div>
        ) : (
          <div className="resource-grid">
            {donations.map((donation) => (
              <article className="resource-card" key={donation.id}>
                <div className="resource-card-top">
                  <span className="resource-category">
                    {donation.category?.replaceAll('_', ' ')}
                  </span>
                  <span className="resource-status">
                    {donation.status?.replaceAll('_', ' ')}
                  </span>
                </div>

                <h3>{donation.title}</h3>
                <p className="resource-description">
                  {donation.description}
                </p>

                <div className="resource-details">
                  <span>
                    <Package size={16} />
                    {donation.quantity} {donation.unit}
                  </span>
                  <span>
                    <MapPin size={16} />
                    {donation.city}
                  </span>
                </div>

                <div className="resource-donor">
                  Shared by {donation.donorName || 'Community donor'}
                </div>
              </article>
            ))}
          </div>
        )}
      </main>
    </div>
  );
}