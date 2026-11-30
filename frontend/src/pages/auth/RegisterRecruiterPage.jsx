import { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

export default function RegisterRecruiterPage() {
  const navigate = useNavigate();
  const { register } = useAuth();
  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    password: '',
    confirmPassword: '',
    designation: '',
    companyId: '',
    invitationCode: ''
  });
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);
  const [serverError, setServerError] = useState('');
  const [companies, setCompanies] = useState([]);
  const [searchLoading, setSearchLoading] = useState(false);
  const [searchError, setSearchError] = useState('');
  const [searchQuery, setSearchQuery] = useState('');

  useEffect(() => {
    const debounce = setTimeout(async () => {
      if (searchQuery.length >= 2) {
        setSearchLoading(true);
        try {
          const response = await api.get('/public/companies/search', { params: { q: searchQuery } });
          setCompanies(response.data.data || []);
          setSearchError('');
        } catch (err) {
          setCompanies([]);
          setSearchError(err.response?.data?.message || 'Could not load companies. Please try again.');
        } finally {
          setSearchLoading(false);
        }
      } else {
        setCompanies([]);
        setSearchError('');
      }
    }, 300);
    return () => clearTimeout(debounce);
  }, [searchQuery]);

  const validate = () => {
    const newErrors = {};
    if (!formData.fullName.trim()) newErrors.fullName = 'Full name is required';
    if (!formData.email.trim()) newErrors.email = 'Email is required';
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email)) newErrors.email = 'Invalid email format';
    if (!formData.password) newErrors.password = 'Password is required';
    else if (formData.password.length < 10) newErrors.password = 'Password must be at least 10 characters';
    if (formData.password !== formData.confirmPassword) newErrors.confirmPassword = 'Passwords do not match';
    if (!formData.designation.trim()) newErrors.designation = 'Designation is required';
    if (searchQuery && !formData.companyId) newErrors.company = 'Choose a company from the results or clear the search to register independently';
    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError('');
    if (!validate()) return;
    setLoading(true);

    try {
      await register(
        {
          fullName: formData.fullName.trim(),
          email: formData.email.trim().toLowerCase(),
          password: formData.password,
          designation: formData.designation.trim(),
          companyId: formData.companyId || null
        },
        '/auth/register/recruiter'
      );
      navigate('/login?registered=1', { replace: true });
    } catch (err) {
      setServerError(err.response?.data?.message || 'Registration failed. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target;
    setFormData(prev => ({ ...prev, [name]: type === 'checkbox' ? checked : value }));
    if (errors[name]) setErrors(prev => ({ ...prev, [name]: '' }));
  };

  return (
    <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
      <div className="card-body p-4 p-md-5">
        <div className="text-center mb-4">
          
          <h2 className="mt-3 fw-bold">Join as a recruiter</h2>
          <p className="text-muted">Start hiring top talent</p>
        </div>

        {serverError && (
          <div className="alert alert-danger alert-dismissible fade show" role="alert">
            {serverError}
            <button type="button" className="btn-close" data-bs-dismiss="alert"></button>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="mb-3">
            <label htmlFor="fullName" className="form-label fw-medium">Full name</label>
            <input
              type="text"
              id="fullName"
              name="fullName"
              className={`form-control form-control-lg ${errors.fullName ? 'is-invalid' : ''}`}
              value={formData.fullName}
              onChange={handleChange}
              required
              autoComplete="name"
              placeholder="John Doe"
            />
            {errors.fullName && <div className="invalid-feedback">{errors.fullName}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="email" className="form-label fw-medium">Email address</label>
            <input
              type="email"
              id="email"
              name="email"
              className={`form-control form-control-lg ${errors.email ? 'is-invalid' : ''}`}
              value={formData.email}
              onChange={handleChange}
              required
              autoComplete="email"
              placeholder="you@company.com"
            />
            {errors.email && <div className="invalid-feedback">{errors.email}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="password" className="form-label fw-medium">Password</label>
            <input
              type="password"
              id="password"
              name="password"
              className={`form-control form-control-lg ${errors.password ? 'is-invalid' : ''}`}
              value={formData.password}
              onChange={handleChange}
              required
              autoComplete="new-password"
              placeholder="At least 10 characters"
            />
            {errors.password && <div className="invalid-feedback">{errors.password}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="confirmPassword" className="form-label fw-medium">Confirm password</label>
            <input
              type="password"
              id="confirmPassword"
              name="confirmPassword"
              className={`form-control form-control-lg ${errors.confirmPassword ? 'is-invalid' : ''}`}
              value={formData.confirmPassword}
              onChange={handleChange}
              required
              autoComplete="new-password"
              placeholder="Confirm your password"
            />
            {errors.confirmPassword && <div className="invalid-feedback">{errors.confirmPassword}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="designation" className="form-label fw-medium">Designation</label>
            <input
              type="text"
              id="designation"
              name="designation"
              className={`form-control form-control-lg ${errors.designation ? 'is-invalid' : ''}`}
              value={formData.designation}
              onChange={handleChange}
              required
              placeholder="e.g., Senior Technical Recruiter"
            />
            {errors.designation && <div className="invalid-feedback">{errors.designation}</div>}
          </div>

          <div className="mb-3">
            <label className="form-label fw-medium">Company</label>
            <div className="input-group">
              <input
                type="search"
                className="form-control form-control-lg"
                placeholder="Search verified companies..."
                value={searchQuery}
                onChange={(e) => {
                  setSearchQuery(e.target.value);
                  setFormData(previous => ({ ...previous, companyId: '' }));
                }}
                aria-label="Search verified companies"
              />
              {searchLoading && <span className="input-group-text"><span className="spinner-border spinner-border-sm"></span></span>}
            </div>
            {formData.companyId && <div className="form-text text-success">Selected: {companies.find(company => company.id === formData.companyId)?.name || searchQuery}</div>}
            {!formData.companyId && companies.length > 0 && (
              <div className="list-group mt-2">
                {companies.map(company => (
                  <button key={company.id} type="button" className="list-group-item list-group-item-action" onClick={() => {
                    setFormData(previous => ({ ...previous, companyId: company.id }));
                    setSearchQuery(company.name);
                    setCompanies([]);
                    setErrors(previous => ({ ...previous, company: '' }));
                  }}>{company.name}</button>
                ))}
              </div>
            )}
            {errors.company && <div className="text-danger small mt-1">{errors.company}</div>}
            {searchError && <div className="text-danger small mt-1" role="alert">{searchError}</div>}
            {!searchError && searchQuery.length >= 2 && !searchLoading && companies.length === 0 && <div className="form-text">No verified companies found. You can leave this blank to register independently.</div>}
            <div className="form-text">Optional. Choose a verified company to request membership, or leave blank to register independently.</div>
          </div>

          <button type="submit" className="btn btn-primary btn-lg w-100 mb-3" disabled={loading}>
            {loading ? (
              <span className="d-flex align-items-center justify-content-center gap-2">
                <span className="spinner-border spinner-border-sm" role="status"></span>
                Creating account...
              </span>
            ) : (
              'Create account'
            )}
          </button>
        </form>

        <div className="text-center">
          <p className="text-muted mb-0">Already have an account? <Link to="/login" className="fw-medium">Sign in</Link></p>
        </div>
      </div>
    </div>
  );
}