
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Heart, ArrowLeft, Send, CheckCircle,
  AlertCircle
} from 'lucide-react';
import api from '../services/api';
import './CreateRequest.css';

const initialForm = {
  title: '',
  description: '',
  category: '',
  quantity: '',
  unit: '',
  urgency: 'MEDIUM',
  neededBy: '',
  deliveryAddress: '',
  city: '',
  postalCode: ''
};

export default function CreateRequest() {
  const navigate = useNavigate();

  const [form, setForm] = useState(initialForm);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);

  const handleChange = (event) => {
    const { name, value } = event.target;

    setForm((previous) => ({
      ...previous,
      [name]: value
    }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');
    setLoading(true);

    try {
      const payload = {
        ...form,
        quantity: Number(form.quantity),
        neededBy: form.neededBy || null
      };

      await api.post('/requests', payload);

      setSuccess(true);
      setForm(initialForm);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to submit your request. Please try again.'
      );
    } finally {
      setLoading(false);
    }
  };

  if (success) {
    return (
      <div className="create-request-page">
        <div className="request-success">
          <CheckCircle size={55} />
          <h1>Request Submitted!</h1>
          <p>
            Your resource request has been successfully created.
            The ReLink community can now help fulfil your needs.
          </p>
          <button onClick={() => navigate('/dashboard')}>
            Back to Dashboard
          </button>
          <button
            className="request-another-button"
            onClick={() => setSuccess(false)}
          >
            Create Another Request
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="create-request-page">
      <header className="create-request-header">
        <Link to="/dashboard" className="create-request-brand">
          <Heart size={25} /> ReLink
        </Link>

        <Link to="/dashboard" className="create-request-back">
          <ArrowLeft size={17} /> Dashboard
        </Link>
      </header>

      <main className="create-request-container">
        <div className="create-request-heading">
          <p>HELP US CONNECT THE NEED</p>
          <h1>Create a Resource Request</h1>
          <span>
            Tell the community what your organisation needs.
          </span>
        </div>

        <form className="create-request-form" onSubmit={handleSubmit}>
          {error && (
            <div className="request-error">
              <AlertCircle size={18} />
              {error}
            </div>
          )}

          <section className="request-form-section">
            <h2>Resource Information</h2>

            <div className="request-field">
              <label htmlFor="title">Request Title *</label>
              <input
                id="title"
                name="title"
                value={form.title}
                onChange={handleChange}
                placeholder="e.g. Winter blankets for families"
                required
              />
            </div>

            <div className="request-field">
              <label htmlFor="description">Description *</label>
              <textarea
                id="description"
                name="description"
                value={form.description}
                onChange={handleChange}
                placeholder="Explain why these resources are needed..."
                rows="4"
                required
              />
            </div>

            <div className="request-form-grid">
              <div className="request-field">
                <label htmlFor="category">Category *</label>
                <select
                  id="category"
                  name="category"
                  value={form.category}
                  onChange={handleChange}
                  required
                >
                  <option value="">Select category</option>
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

              <div className="request-field">
                <label htmlFor="urgency">Urgency *</label>
                <select
                  id="urgency"
                  name="urgency"
                  value={form.urgency}
                  onChange={handleChange}
                  required
                >
                  <option value="LOW">Low</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HIGH">High</option>
                  <option value="CRITICAL">Critical</option>
                </select>
              </div>
            </div>

            <div className="request-form-grid">
              <div className="request-field">
                <label htmlFor="quantity">Required Quantity *</label>
                <input
                  id="quantity"
                  name="quantity"
                  type="number"
                  min="1"
                  value={form.quantity}
                  onChange={handleChange}
                  placeholder="e.g. 100"
                  required
                />
              </div>

              <div className="request-field">
                <label htmlFor="unit">Unit *</label>
                <input
                  id="unit"
                  name="unit"
                  value={form.unit}
                  onChange={handleChange}
                  placeholder="e.g. pieces, kg, packets"
                  required
                />
              </div>
            </div>

            <div className="request-field">
              <label htmlFor="neededBy">Required By (Optional)</label>
              <input
                id="neededBy"
                name="neededBy"
                type="date"
                min={new Date().toLocaleDateString('en-CA')}
                value={form.neededBy}
                onChange={handleChange}
              />
            </div>
          </section>

          <section className="request-form-section">
            <h2>Delivery Information</h2>

            <div className="request-field">
              <label htmlFor="deliveryAddress">Delivery Address *</label>
              <textarea
                id="deliveryAddress"
                name="deliveryAddress"
                value={form.deliveryAddress}
                onChange={handleChange}
                placeholder="Enter complete delivery address"
                rows="3"
                required
              />
            </div>

            <div className="request-form-grid">
              <div className="request-field">
                <label htmlFor="city">City *</label>
                <input
                  id="city"
                  name="city"
                  value={form.city}
                  onChange={handleChange}
                  placeholder="e.g. Bengaluru"
                  required
                />
              </div>

              <div className="request-field">
                <label htmlFor="postalCode">Postal Code *</label>
                <input
                  id="postalCode"
                  name="postalCode"
                  value={form.postalCode}
                  onChange={handleChange}
                  placeholder="e.g. 560001"
                  required
                />
              </div>
            </div>
          </section>

          <button
            type="submit"
            className="submit-resource-request"
            disabled={loading}
          >
            <Send size={17} />
            {loading ? 'Submitting...' : 'Submit Resource Request'}
          </button>

          <p className="request-form-note">
            Your request will be registered under your NGO account.
          </p>
        </form>
      </main>
    </div>
  );
}
