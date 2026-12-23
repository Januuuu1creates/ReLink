
import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { Heart, ArrowLeft, Package, CheckCircle } from 'lucide-react';
import api from '../services/api';
import "../pages/Donation.css";
export default function Donate() {
  const navigate = useNavigate();

  const [formData, setFormData] = useState({
    title: '',
    description: '',
    category: 'BLANKETS',
    quantity: 1,
    unit: 'pieces',
    condition: 'GOOD',
    pickupAddress: '',
    city: '',
    postalCode: ''
  });

  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);

  const handleChange = (e) => {
    const { name, value } = e.target;

    setFormData((previous) => ({
      ...previous,
      [name]: name === 'quantity' ? Number(value) : value
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);

    try {
      await api.post('/donations', formData);
      setSuccess(true);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to create donation. Please try again.'
      );
    } finally {
      setLoading(false);
    }
  };

  if (success) {
    return (
      <div className="donation-page">
        <div className="donation-success">
          <CheckCircle size={55} />
          <h1>Donation Listed!</h1>
          <p>Your generosity could make someone's day better.</p>
          <button onClick={() => navigate('/dashboard')}>
            Back to Dashboard
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="donation-page">
      <header className="donation-header">
        <Link to="/dashboard" className="donation-brand">
          <Heart size={25} /> ReLink
        </Link>
        <Link to="/dashboard" className="donation-back">
          <ArrowLeft size={17} /> Dashboard
        </Link>
      </header>

      <main className="donation-container">
        <div className="donation-heading">
          <div className="donation-icon">
            <Package size={28} />
          </div>
          <p>MAKE A DIFFERENCE</p>
          <h1>Share what you can.</h1>
          <span>List your unused resources and help them reach someone who needs them.</span>
        </div>

        <form className="donation-form" onSubmit={handleSubmit}>
          <h2>Donation details</h2>

          <label>Donation title</label>
          <input
            name="title"
            value={formData.title}
            onChange={handleChange}
            placeholder="e.g. Warm winter blankets"
            maxLength={150}
            required
          />

          <label>Description</label>
          <textarea
            name="description"
            value={formData.description}
            onChange={handleChange}
            placeholder="Describe the items you are donating..."
            maxLength={1000}
            rows={4}
            required
          />

          <div className="donation-fields">
            <div>
              <label>Category</label>
              <select name="category" value={formData.category} onChange={handleChange}>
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

            <div>
              <label>Condition</label>
              <select name="condition" value={formData.condition} onChange={handleChange}>
                <option value="NEW">New</option>
                <option value="GOOD">Good</option>
                <option value="USABLE">Usable</option>
              </select>
            </div>
          </div>

          <div className="donation-fields">
            <div>
              <label>Quantity</label>
              <input
                type="number"
                name="quantity"
                min="1"
                value={formData.quantity}
                onChange={handleChange}
                required
              />
            </div>

            <div>
              <label>Unit</label>
              <input
                name="unit"
                value={formData.unit}
                onChange={handleChange}
                maxLength={30}
                placeholder="pieces, kg, boxes..."
                required
              />
            </div>
          </div>

          <h2>Pickup information</h2>

          <label>Pickup address</label>
          <textarea
            name="pickupAddress"
            value={formData.pickupAddress}
            onChange={handleChange}
            maxLength={255}
            placeholder="Enter complete pickup address"
            rows={2}
            required
          />

          <div className="donation-fields">
            <div>
              <label>City</label>
              <input
                name="city"
                value={formData.city}
                onChange={handleChange}
                maxLength={100}
                placeholder="e.g. Bengaluru"
                required
              />
            </div>

            <div>
              <label>Postal code</label>
              <input
                name="postalCode"
                value={formData.postalCode}
                onChange={handleChange}
                maxLength={20}
                placeholder="PIN code"
                required
              />
            </div>
          </div>

          {error && <p className="donation-error">{error}</p>}

          <button type="submit" disabled={loading}>
            {loading ? 'Publishing...' : 'Publish Donation'}
          </button>
        </form>
      </main>
    </div>
  );
}
