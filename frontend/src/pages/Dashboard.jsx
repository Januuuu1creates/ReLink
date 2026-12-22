
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Heart, Package, HandHeart, Users, MapPin,
  LogOut, ArrowRight, Clock, TrendingUp, Sparkles
} from 'lucide-react';
import api from '../services/api';
import './Dashboard.css';

export default function Dashboard() {
  const navigate = useNavigate();
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetchUser = async () => {
      try {
        const response = await api.get('/auth/me');
        setUser(response.data);
      } catch (err) {
        sessionStorage.removeItem('relinkToken');
        navigate('/login');
      } finally {
        setLoading(false);
      }
    };

    fetchUser();
  }, [navigate]);

  const handleLogout = () => {
    sessionStorage.removeItem('relinkToken');
    navigate('/login');
  };

  if (loading) {
    return (
      <div className="dashboard-loading">
        Loading your ReLink dashboard...
      </div>
    );
  }

  if (!user) {
    return (
      <div className="dashboard-loading">
        Please log in again.
      </div>
    );
  }

  const role = user.role;

  const actions = {
    DONOR: [
      {
        title: 'Donate Resources',
        description: 'Share items you no longer need.',
        icon: Package,
        path: '/donate'
      },
      {
        title: 'My Donations',
        description: 'Track your listed resources.',
        icon: Heart,
        path: '/my-donations'
      },
      {
        title: 'My Allocations',
        description: 'Review requests for your donated resources.',
        icon: Package,
        path: '/allocations'
      }
    ],

    NGO: [
      {
        title: 'Find Resources',
        description: 'Discover available donations.',
        icon: Package,
        path: '/find-resources'
      },
      {
        title: 'Create Request',
        description: 'Request resources for your community.',
        icon: HandHeart,
        path: '/create-request'
      },
      {
        title: 'My Requests',
        description: 'Track your organisation’s resource requests.',
        icon: Clock,
        path: '/my-requests'
      },
      {
        title: 'Smart Matches',
        description: 'Discover donations matched to your requests.',
        icon: Sparkles,
        path: '/smart-matches'
      },
      {
        title: 'My Allocations',
        description: 'Track your resource allocations and deliveries.',
        icon: Package,
        path: '/allocations'
      }
    ],

    VOLUNTEER: [
      {
        title: 'My Assignments',
        description: 'View your volunteer activities.',
        icon: Users,
        path: null
      },
      {
        title: 'Explore Opportunities',
        description: 'Help deliver resources to people.',
        icon: MapPin,
        path: null
      }
    ],

    ADMIN: [
      {
        title: 'Manage Platform',
        description: 'Oversee ReLink activities.',
        icon: TrendingUp,
        path: null
      }
    ]
  };

  return (
    <div className="dashboard-page">
      <header className="dashboard-header">
        <div className="dashboard-brand">
          <Heart size={26} />
          <span>ReLink</span>
        </div>

        <button className="logout-button" onClick={handleLogout}>
          <LogOut size={17} />
          Log Out
        </button>
      </header>

      <main className="dashboard-main">
        <section className="dashboard-welcome">
          <p className="dashboard-eyebrow">
            YOUR COMMUNITY. YOUR IMPACT.
          </p>

          <h1>Welcome, {user.fullName || 'Friend'}!</h1>

          <p>Every resource shared creates a new possibility.</p>

          <span className="role-badge">{role}</span>
        </section>

        <section className="dashboard-section">
          <div className="section-heading">
            <div>
              <p className="dashboard-eyebrow">GET STARTED</p>
              <h2>Your ReLink workspace</h2>
            </div>
          </div>

          <div className="dashboard-grid">
            {(actions[role] || []).map((action) => {
              const Icon = action.icon;

              return (
                <article
                  className="dashboard-card"
                  key={action.title}
                  onClick={() => action.path && navigate(action.path)}
                  style={{
                    cursor: action.path ? 'pointer' : 'default'
                  }}
                >
                  <div className="dashboard-card-icon">
                    <Icon size={25} />
                  </div>

                  <h3>{action.title}</h3>

                  <p>{action.description}</p>

                  <span className="dashboard-card-link">
                    {action.path ? 'Get started' : 'Coming soon'}
                    <ArrowRight size={16} />
                  </span>
                </article>
              );
            })}
          </div>
        </section>

        <section className="dashboard-impact">
          <Clock size={22} />

          <div>
            <h3>Small actions. Real impact.</h3>
            <p>
              ReLink is building a community where useful resources
              reach people who need them.
            </p>
          </div>
        </section>
      </main>

      <footer className="dashboard-footer">
        ReLink — Connecting Resources. Changing Lives.
      </footer>
    </div>
  );
}
