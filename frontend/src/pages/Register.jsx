
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Heart, User, Mail, Lock, Phone, ArrowRight } from 'lucide-react';
import api, { getApiErrorMessage } from '../services/api';
import './Auth.css';

function Register() {
  const navigate = useNavigate();

  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    phoneNumber: '',
    password: '',
    role: 'DONOR'
  });

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value
    });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);

    try {
      await api.post('/auth/register', formData);

      alert('Account created successfully! Please sign in.');
      navigate('/login');
    } catch (err) {
      const message = getApiErrorMessage(err, 'Registration failed. Please try again.');
      setError(message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card register-card">
        <Link to="/" className="brand">
          <span className="brand-icon"><Heart size={20} /></span>
          ReLink<span className="brand-dot">.</span>
        </Link>

        <h1>Join ReLink.</h1>
        <p className="auth-subtitle">
          Be part of a community that makes resources matter.
        </p>

        <form onSubmit={handleSubmit}>
          <label>Full name</label>
          <div className="auth-input">
            <User size={18} />
            <input name="fullName" placeholder="Your full name"
              value={formData.fullName} onChange={handleChange} required />
          </div>

          <label>Email address</label>
          <div className="auth-input">
            <Mail size={18} />
            <input name="email" type="email" placeholder="you@example.com"
              value={formData.email} onChange={handleChange} required />
          </div>

          <label>Phone number</label>
          <div className="auth-input">
            <Phone size={18} />
            <input name="phoneNumber" type="tel" placeholder="Your phone number"
              value={formData.phoneNumber} onChange={handleChange} required />
          </div>

          <label>Password</label>
          <div className="auth-input">
            <Lock size={18} />
            <input name="password" type="password"
              placeholder="Create a password"
              value={formData.password} onChange={handleChange}
              minLength={8} required />
          </div>

          <label>I want to join as</label>
          <select name="role" value={formData.role}
            onChange={handleChange} className="auth-select">
            <option value="DONOR">Donor – Share resources</option>
            <option value="NGO">NGO – Request resources</option>
            <option value="VOLUNTEER">Volunteer – Help communities</option>
          </select>

          {error && <p className="auth-error">{error}</p>}

          <button type="submit" className="auth-submit" disabled={loading}>
            {loading ? 'Creating account...' : 'Create account'}
            {!loading && <ArrowRight size={18} />}
          </button>
        </form>

        <p className="auth-switch">
          Already have an account? <Link to="/login">Sign in</Link>
        </p>

        <Link to="/" className="back-home">← Back to home</Link>
      </div>
    </div>
  );
}

export default Register;
