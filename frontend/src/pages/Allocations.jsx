
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Heart, ArrowLeft, Package, Clock, CheckCircle,
  XCircle, Truck, RefreshCw, AlertCircle
} from 'lucide-react';
import api from '../services/api';
import './Allocations.css';

const statusSteps = [
  'PENDING',
  'ACCEPTED',
  'PICKUP_SCHEDULED',
  'IN_TRANSIT',
  'DELIVERED'
];

function getStatusIcon(status) {
  if (status === 'DELIVERED') return CheckCircle;
  if (status === 'REJECTED' || status === 'CANCELLED') return XCircle;
  if (status === 'IN_TRANSIT' || status === 'PICKUP_SCHEDULED') return Truck;
  return Clock;
}

export default function Allocations() {
  const [allocations, setAllocations] = useState([]);
  const [role, setRole] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [processingId, setProcessingId] = useState(null);

  const fetchAllocations = async () => {
    setLoading(true);
    setError('');

    try {
      const [allocationResponse, userResponse] = await Promise.all([
        api.get('/allocations/my'),
        api.get('/auth/me')
      ]);

      setAllocations(allocationResponse.data);
      setRole(userResponse.data.role);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to load your allocations.'
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchAllocations();
  }, []);

  const handleAction = async (id, action) => {
    setProcessingId(id);
    setError('');
    setMessage('');

    try {
      await api.patch(`/allocations/${id}/${action}`);

      setMessage(
        action === 'accept'
          ? 'Allocation accepted successfully!'
          : 'Allocation rejected successfully!'
      );

      await fetchAllocations();
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to update this allocation.'
      );
    } finally {
      setProcessingId(null);
    }
  };

  const handleStatusUpdate = async (id, status) => {
    const isCancellation = status === 'CANCELLED';

    if (
      isCancellation &&
      !window.confirm(
        'Are you sure you want to cancel this allocation? The allocated quantities will be restored.'
      )
    ) {
      return;
    }

    setProcessingId(id);
    setError('');
    setMessage('');

    try {
      await api.patch(`/allocations/${id}/status`, { status });

      setMessage(
        isCancellation
          ? 'Allocation cancelled. Donation and request quantities have been restored.'
          : `Allocation updated to ${status.replaceAll('_', ' ')}.`
      );

      await fetchAllocations();
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Unable to update allocation status.'
      );
    } finally {
      setProcessingId(null);
    }
  };

  const getNextStatus = (status) => {
    const transitions = {
      ACCEPTED: 'PICKUP_SCHEDULED',
      PICKUP_SCHEDULED: 'IN_TRANSIT',
      IN_TRANSIT: 'DELIVERED'
    };

    return transitions[status] || null;
  };

  const formatStatus = (status) => status.replaceAll('_', ' ');

  return (
    <div className="allocations-page">
      <header className="allocations-header">
        <Link to="/dashboard" className="allocations-brand">
          <Heart size={25} />
          ReLink
        </Link>

        <Link to="/dashboard" className="allocations-back">
          <ArrowLeft size={17} />
          Dashboard
        </Link>
      </header>

      <main className="allocations-container">
        <div className="allocations-heading">
          <div>
            <p>RESOURCE DISTRIBUTION TRACKER</p>
            <h1><Package size={30} /> My Allocations</h1>
            <span>
              Track resource requests, approvals and deliveries.
            </span>
          </div>

          <button
            className="refresh-allocations"
            onClick={fetchAllocations}
            disabled={loading}
          >
            <RefreshCw size={17} />
            Refresh
          </button>
        </div>

        <div className="allocation-summary">
          <Package size={21} />
          <span>
            {allocations.length} allocation
            {allocations.length !== 1 ? 's' : ''}
          </span>
        </div>

        {message && (
          <div className="allocation-success">
            <CheckCircle size={18} />
            {message}
          </div>
        )}

        {error && (
          <div className="allocation-error">
            <AlertCircle size={18} />
            {error}
          </div>
        )}

        {loading && (
          <div className="allocation-message">
            Loading your allocations...
          </div>
        )}

        {!loading && allocations.length === 0 && !error && (
          <div className="allocation-empty">
            <Package size={48} />
            <h2>No allocations yet</h2>
            <p>
              Your resource allocation activity will appear here.
            </p>
          </div>
        )}

        {!loading && allocations.length > 0 && (
          <div className="allocations-grid">
            {allocations.map((allocation) => {
              const StatusIcon = getStatusIcon(allocation.status);
              const nextStatus = getNextStatus(allocation.status);
              const isProcessing = processingId === allocation.id;

              const canCancel =
                role === 'NGO' &&
                ['PENDING', 'ACCEPTED', 'PICKUP_SCHEDULED'].includes(
                  allocation.status
                );

              return (
                <article className="allocation-card" key={allocation.id}>
                  <div className="allocation-card-top">
                    <span className="allocation-id">
                      ALLOCATION #{allocation.id}
                    </span>

                    <span className={`allocation-status status-${allocation.status.toLowerCase()}`}>
                      <StatusIcon size={15} />
                      {formatStatus(allocation.status)}
                    </span>
                  </div>

                  <h2>{allocation.donationTitle}</h2>

                  <div className="allocation-details">
                    <div>
                      <span>RESOURCE REQUEST</span>
                      <strong>{allocation.requestTitle}</strong>
                    </div>

                    <div>
                      <span>ALLOCATED QUANTITY</span>
                      <strong>
                        {allocation.allocatedQuantity} {allocation.unit}
                      </strong>
                    </div>

                    <div>
                      <span>DONOR</span>
                      <strong>{allocation.donorName}</strong>
                    </div>

                    <div>
                      <span>NGO</span>
                      <strong>{allocation.ngoName}</strong>
                    </div>
                  </div>

                  <div className="allocation-progress">
                    <h3>Allocation progress</h3>

                    <div className="allocation-steps">
                      {statusSteps.map((step, index) => {
                        const currentIndex = statusSteps.indexOf(allocation.status);
                        const completed =
                          currentIndex >= 0 && index <= currentIndex;

                        return (
                          <div
                            className={`allocation-step ${completed ? 'completed' : ''}`}
                            key={step}
                          >
                            <span className="step-dot">
                              {completed ? '✓' : index + 1}
                            </span>
                            <span>{formatStatus(step)}</span>
                          </div>
                        );
                      })}
                    </div>
                  </div>

                  {role === 'DONOR' && allocation.status === 'PENDING' && (
                    <div className="allocation-actions">
                      <button
                        className="accept-allocation"
                        onClick={() => handleAction(allocation.id, 'accept')}
                        disabled={isProcessing}
                      >
                        {isProcessing ? 'Processing...' : 'Accept'}
                      </button>

                      <button
                        className="reject-allocation"
                        onClick={() => handleAction(allocation.id, 'reject')}
                        disabled={isProcessing}
                      >
                        {isProcessing ? 'Processing...' : 'Reject'}
                      </button>
                    </div>
                  )}

                  {canCancel && (
                    <button
                      className="cancel-allocation"
                      onClick={() => handleStatusUpdate(allocation.id, 'CANCELLED')}
                      disabled={isProcessing}
                    >
                      {isProcessing ? 'Processing...' : 'Cancel Allocation'}
                    </button>
                  )}

                  {role === 'NGO' && nextStatus && (
                    <button
                      className="advance-allocation"
                      onClick={() => handleStatusUpdate(allocation.id, nextStatus)}
                      disabled={isProcessing}
                    >
                      {isProcessing
                        ? 'Updating...'
                        : `Update to ${formatStatus(nextStatus)}`}
                    </button>
                  )}

                  <div className="allocation-date">
                    Created: {new Date(allocation.createdAt).toLocaleString()}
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
