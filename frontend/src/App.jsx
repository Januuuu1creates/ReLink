
import { Routes, Route, Link, useNavigate } from 'react-router-dom';
import Login from './pages/Login';
import Register from './pages/Register';
import Dashboard from './pages/Dashboard';
import Donate from "./components/Donate";
import MyDonations from './pages/MyDonations';
import FindResources from './pages/FindResources';
import CreateRequest from './pages/CreateRequest';
import MyRequests from './pages/MyRequests';
import SmartMatches from './pages/SmartMatches';
import Allocations from './pages/Allocations';

import {
  ArrowRight,
  Heart,
  Package,
  HandHeart,
  Users,
  MapPin,
  ShieldCheck,
  Snowflake,
  BookOpen,
  Shirt,
  Utensils,
  Sparkles
} from 'lucide-react';

import './App.css';

function HomePage() {
  const navigate = useNavigate();

  const categories = [
    { name: 'Winter Clothing', detail: 'Jackets, sweaters & warm clothes', icon: Shirt },
    { name: 'Blankets', detail: 'Warmth for colder nights', icon: Package },
    { name: 'Food & Essentials', detail: 'Food supplies and daily needs', icon: Utensils },
    { name: 'Books & Education', detail: 'Give knowledge a second life', icon: BookOpen }
  ];

  return (
    <div className="app">
      <nav className="navbar">
        <Link to="/" className="brand">
          <span className="brand-icon"><Heart size={21} fill="currentColor" /></span>
          ReLink<span className="brand-dot">.</span>
        </Link>

        <div className="nav-links">
          <a href="#about">About</a>
          <a href="#categories">Explore Resources</a>
          <a href="#impact">Our Impact</a>
        </div>

        <div className="nav-actions">
          <button className="login-btn" onClick={() => navigate('/login')}>
            Log in
          </button>
          <button className="nav-cta" onClick={() => navigate('/register')}>
            Get Started <ArrowRight size={16} />
          </button>
        </div>
      </nav>

      <main>
        <section className="hero">
          <div className="hero-content">
            <div className="eyebrow">
              <Snowflake size={15} /> WINTER RELIEF 2026
            </div>

            <h1>
              A little warmth.<br />
              <span>A lot of hope.</span>
            </h1>

            <p className="hero-description">
              Every unused resource can make a difference.
              ReLink connects people who have with people who need,
              turning generosity into meaningful impact.
            </p>

            <div className="hero-actions">
              <button className="primary-btn" onClick={() => navigate('/login')}>
                Donate Resources <ArrowRight size={18} />
              </button>
              <button className="secondary-btn" onClick={() => navigate('/register')}>
                Request Help
              </button>
            </div>

            <div className="trust-note">
              <ShieldCheck size={17} />
              Connecting communities. Delivering dignity.
            </div>
          </div>

          <div className="hero-visual">
            <div className="visual-card">
              <div className="visual-top">
                <span><Sparkles size={16} /> COMMUNITY CARE</span>
                <span className="live-dot">● LIVE</span>
              </div>

              <div className="warmth-illustration">
                <div className="sun-circle">☀</div>
                <div className="hands">♡</div>
                <div className="scarf">〰</div>
              </div>

              <div className="visual-message">
                <span className="message-label">THE POWER OF SHARING</span>
                <h3>Someone's extra<br />can be someone's enough.</h3>
                <p>Small acts. Stronger communities.</p>
              </div>
            </div>

            <div className="floating-card">
              <div className="floating-icon"><HandHeart size={22} /></div>
              <div>
                <strong>Give with purpose</strong>
                <p>Make every resource count.</p>
              </div>
            </div>
          </div>
        </section>

        <section className="impact-strip" id="impact">
          <div>
            <strong>One platform</strong>
            <span>Multiple communities</span>
          </div>
          <div>
            <strong><Users size={20} /> People first</strong>
            <span>Built around real needs</span>
          </div>
          <div>
            <strong><MapPin size={20} /> Local impact</strong>
            <span>Resources closer to home</span>
          </div>
          <div>
            <strong><Heart size={20} /> Every season</strong>
            <span>Giving beyond winter</span>
          </div>
        </section>

        <section className="categories-section" id="categories">
          <div className="section-heading">
            <div>
              <span className="section-kicker">MAKE A DIFFERENCE</span>
              <h2>Give what matters.</h2>
              <p>Find a resource category and help someone today.</p>
            </div>
            <a href="#categories" className="explore-link">
              Explore all <ArrowRight size={17} />
            </a>
          </div>

          <div className="category-grid">
            {categories.map((category) => {
              const Icon = category.icon;

              return (
                <article className="category-card" key={category.name}>
                  <div className="category-icon"><Icon size={25} /></div>
                  <h3>{category.name}</h3>
                  <p>{category.detail}</p>
                  <ArrowRight className="category-arrow" size={19} />
                </article>
              );
            })}
          </div>
        </section>

        <section className="mission-section" id="about">
          <div>
            <span className="section-kicker">OUR MISSION</span>
            <h2>Resources should reach people, not remain unused.</h2>
          </div>
          <p>
            ReLink brings donors, NGOs and volunteers together through
            smarter resource discovery and matching. Because helping
            should be simple, transparent and accessible.
          </p>
        </section>
      </main>

      <footer className="footer">
        <Link to="/" className="brand">
          <span className="brand-icon"><Heart size={18} fill="currentColor" /></span>
          ReLink<span className="brand-dot">.</span>
        </Link>
        <p>Connecting Resources. Changing Lives.</p>
        <span>© 2026 ReLink</span>
      </footer>
    </div>
  );
}

function App() {
  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route path="/dashboard" element={<Dashboard />} />
      <Route path="/donate" element={<Donate />} />
      <Route path="/my-donations" element={<MyDonations />} />
      <Route path="/find-resources" element={<FindResources />} />
      <Route path="/create-request" element={<CreateRequest />} />
      <Route path="/my-requests" element={<MyRequests />} />
      <Route path="/smart-matches" element={<SmartMatches />} />
      <Route path="/allocations" element={<Allocations />} />
    </Routes>
  );
}

export default App;
