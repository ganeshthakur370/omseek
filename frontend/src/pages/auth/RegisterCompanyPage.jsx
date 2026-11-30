import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

export default function RegisterCompanyPage() {
  const navigate = useNavigate();
  const { register } = useAuth();
  const [formData, setFormData] = useState({
    companyName: '',
    officialEmail: '',
    website: '',
    industry: '',
    description: '',
    headquarters: '',
    size: '',
    password: '',
    confirmPassword: '',
    terms: false
  });
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);
  const [serverError, setServerError] = useState('');
  const [logoFile, setLogoFile] = useState(null);
  const [docFiles, setDocFiles] = useState([]);

  const validate = () => {
    const newErrors = {};
    if (!formData.companyName.trim()) newErrors.companyName = 'Company name is required';
    if (!formData.officialEmail.trim()) newErrors.officialEmail = 'Official email is required';
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.officialEmail)) newErrors.officialEmail = 'Invalid email format';
    if (!formData.website.trim()) newErrors.website = 'Website is required';
    else if (!/^https?:\/\/.+/.test(formData.website)) newErrors.website = 'Website must start with http:// or https://';
    if (!formData.industry) newErrors.industry = 'Industry is required';
    if (!formData.description.trim()) newErrors.description = 'Description is required';
    if (!formData.headquarters.trim()) newErrors.headquarters = 'Headquarters is required';
    if (!formData.size) newErrors.size = 'Company size is required';
    if (!formData.password) newErrors.password = 'Password is required';
    else if (formData.password.length < 10) newErrors.password = 'Password must be at least 10 characters';
    if (formData.password !== formData.confirmPassword) newErrors.confirmPassword = 'Passwords do not match';
    if (!formData.terms) newErrors.terms = 'You must accept the terms and conditions';
    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError('');
    if (!validate()) return;
    setLoading(true);

    const form = new FormData();
    form.append('companyName', formData.companyName.trim());
    form.append('officialEmail', formData.officialEmail.trim().toLowerCase());
    form.append('website', formData.website.trim());
    form.append('industry', formData.industry);
    form.append('description', formData.description.trim());
    form.append('headquarters', formData.headquarters.trim());
    form.append('size', formData.size);
    form.append('password', formData.password);
    if (logoFile) form.append('logo', logoFile);
    docFiles.forEach(f => form.append('documents', f));

    try {
      await api.post('/auth/register/company', form);
      navigate('/login?registered=1', { replace: true });
    } catch (err) {
      setServerError(err.response?.data?.message || 'Registration failed. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData(prev => ({ ...prev, [name]: value }));
    if (errors[name]) setErrors(prev => ({ ...prev, [name]: '' }));
  };

  const handleLogoChange = (e) => {
    const file = e.target.files[0];
    if (file) {
      if (file.size > 5 * 1024 * 1024) {
        setErrors(prev => ({ ...prev, logo: 'Logo must be less than 5MB' }));
        return;
      }
      setLogoFile(file);
      setErrors(prev => ({ ...prev, logo: '' }));
    }
  };

  const handleDocsChange = (e) => {
    const files = Array.from(e.target.files);
    if (files.length > 5) {
      setErrors(prev => ({ ...prev, documents: 'Maximum 5 documents allowed' }));
      return;
    }
    const validFiles = files.filter(f => {
      if (f.size > 10 * 1024 * 1024) return false;
      const allowed = ['application/pdf', 'image/png', 'image/jpeg'];
      return allowed.includes(f.type);
    });
    if (validFiles.length !== files.length) {
      setErrors(prev => ({ ...prev, documents: 'Only PDF, PNG, JPG allowed. Max 10MB each.' }));
      return;
    }
    setDocFiles(validFiles);
    setErrors(prev => ({ ...prev, documents: '' }));
  };

  const industries = [
    'Technology', 'Finance', 'Healthcare', 'Education', 'Manufacturing',
    'Retail', 'Media', 'Real Estate', 'Consulting', 'Non-profit', 'Other'
  ];

  const sizes = [
    '1-10', '11-50', '51-200', '201-500', '501-1000', '1001-5000', '5001-10000', '10000+'
  ];

  return (
    <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
      <div className="card-body p-4 p-md-5">
        <div className="text-center mb-4">
          
          <h2 className="mt-3 fw-bold">Register your company</h2>
          <p className="text-muted">Create a company profile to start hiring</p>
        </div>

        {serverError && (
          <div className="alert alert-danger alert-dismissible fade show" role="alert">
            {serverError}
            <button type="button" className="btn-close" data-bs-dismiss="alert"></button>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="mb-3">
            <label htmlFor="companyName" className="form-label fw-medium">Company name</label>
            <input
              type="text"
              id="companyName"
              name="companyName"
              className={`form-control form-control-lg ${errors.companyName ? 'is-invalid' : ''}`}
              value={formData.companyName}
              onChange={handleChange}
              required
              placeholder="Acme Inc."
            />
            {errors.companyName && <div className="invalid-feedback">{errors.companyName}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="officialEmail" className="form-label fw-medium">Official email</label>
            <input
              type="email"
              id="officialEmail"
              name="officialEmail"
              className={`form-control form-control-lg ${errors.officialEmail ? 'is-invalid' : ''}`}
              value={formData.officialEmail}
              onChange={handleChange}
              required
              autoComplete="email"
              placeholder="hr@acme.com"
            />
            {errors.officialEmail && <div className="invalid-feedback">{errors.officialEmail}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="website" className="form-label fw-medium">Website</label>
            <input
              type="url"
              id="website"
              name="website"
              className={`form-control form-control-lg ${errors.website ? 'is-invalid' : ''}`}
              value={formData.website}
              onChange={handleChange}
              required
              placeholder="https://acme.com"
            />
            {errors.website && <div className="invalid-feedback">{errors.website}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="industry" className="form-label fw-medium">Industry</label>
            <select
              id="industry"
              name="industry"
              className={`form-select form-control-lg ${errors.industry ? 'is-invalid' : ''}`}
              value={formData.industry}
              onChange={handleChange}
              required
            >
              <option value="">Select industry</option>
              {industries.map(i => <option key={i} value={i}>{i}</option>)}
            </select>
            {errors.industry && <div className="invalid-feedback">{errors.industry}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="description" className="form-label fw-medium">Description</label>
            <textarea
              id="description"
              name="description"
              className={`form-control ${errors.description ? 'is-invalid' : ''}`}
              value={formData.description}
              onChange={handleChange}
              required
              rows={3}
              placeholder="Describe your company..."
            />
            {errors.description && <div className="invalid-feedback">{errors.description}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="headquarters" className="form-label fw-medium">Headquarters</label>
            <input
              type="text"
              id="headquarters"
              name="headquarters"
              className={`form-control form-control-lg ${errors.headquarters ? 'is-invalid' : ''}`}
              value={formData.headquarters}
              onChange={handleChange}
              required
              placeholder="City, Country"
            />
            {errors.headquarters && <div className="invalid-feedback">{errors.headquarters}</div>}
          </div>

          <div className="mb-3">
            <label htmlFor="size" className="form-label fw-medium">Company size</label>
            <select
              id="size"
              name="size"
              className={`form-select form-control-lg ${errors.size ? 'is-invalid' : ''}`}
              value={formData.size}
              onChange={handleChange}
              required
            >
              <option value="">Select size</option>
              {sizes.map(s => <option key={s} value={s}>{s} employees</option>)}
            </select>
            {errors.size && <div className="invalid-feedback">{errors.size}</div>}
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
              minLength={10}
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
            <label className="form-label fw-medium">Company logo</label>
            <input
              type="file"
              id="logo"
              className={`form-control ${errors.logo ? 'is-invalid' : ''}`}
              accept="image/png,image/jpeg"
              onChange={handleLogoChange}
            />
            {errors.logo && <div className="invalid-feedback">{errors.logo}</div>}
            <div className="form-text">PNG or JPG, max 5MB</div>
          </div>

          <div className="mb-3">
            <label className="form-label fw-medium">Supporting documents</label>
            <input
              type="file"
              id="documents"
              className={`form-control ${errors.documents ? 'is-invalid' : ''}`}
              accept=".pdf,image/png,image/jpeg"
              multiple
              onChange={handleDocsChange}
            />
            {errors.documents && <div className="invalid-feedback">{errors.documents}</div>}
            <div className="form-text">PDF, PNG, JPG. Max 5 files, 10MB each</div>
          </div>

          <div className="mb-4">
            <div className="form-check">
              <input
                type="checkbox"
                id="terms"
                name="terms"
                className={`form-check-input ${errors.terms ? 'is-invalid' : ''}`}
                checked={formData.terms}
                onChange={handleChange}
                required
              />
              <label htmlFor="terms" className="form-check-label small">
                I agree to the <Link to="/terms" className="text-decoration-none">Terms of Service</Link> and <Link to="/privacy" className="text-decoration-none">Privacy Policy</Link>
              </label>
            </div>
            {errors.terms && <div className="invalid-feedback d-block">{errors.terms}</div>}
          </div>

          <button type="submit" className="btn btn-primary btn-lg w-100 mb-3" disabled={loading}>
            {loading ? (
              <span className="d-flex align-items-center justify-content-center gap-2">
                <span className="spinner-border spinner-border-sm" role="status"></span>
                Registering company...
              </span>
            ) : (
              'Register company'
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