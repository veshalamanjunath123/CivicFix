import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { complaintApi } from '../../api/complaintApi';
import { Alert } from '../../components/common/Feedback';
import { Image as ImageIcon } from 'lucide-react';

/**
 * Complaint submission — multipart form matching ComplaintRequest:
 * category, description, location, latitude?, longitude?, image?
 * Client-side checks mirror backend rules (image types + 5MB) for fast
 * feedback; the backend re-validates everything.
 */
const CATEGORIES = [
  'POTHOLE', 'STREETLIGHT', 'DRAINAGE', 'GARBAGE', 'WATER_LEAK',
  'ELECTRICITY', 'ROAD_DAMAGE', 'PUBLIC_TOILET', 'OTHER',
];
const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const MAX_SIZE = 5 * 1024 * 1024; // 5MB — same limit as FileStorageService

export default function CreateComplaint() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ category: '', description: '', location: '', latitude: '', longitude: '' });
  const [image, setImage] = useState(null);
  const [preview, setPreview] = useState(null);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);

  const set = (key) => (e) => {
    setForm({ ...form, [key]: e.target.value });
    setErrors({ ...errors, [key]: undefined });
  };

  const pickImage = (e) => {
    const file = e.target.files?.[0];
    if (!file) { setImage(null); setPreview(null); return; }
    if (!ALLOWED_TYPES.includes(file.type)) {
      setErrors({ ...errors, image: 'Only JPG, PNG, GIF or WebP images are allowed' });
      e.target.value = '';
      return;
    }
    if (file.size > MAX_SIZE) {
      setErrors({ ...errors, image: 'Image must be 5MB or smaller' });
      e.target.value = '';
      return;
    }
    setErrors({ ...errors, image: undefined });
    setImage(file);
    setPreview(URL.createObjectURL(file));
  };

  const validate = () => {
    const errs = {};
    if (!form.category) errs.category = 'Please select a category';
    if (!form.description.trim()) errs.description = 'Description is required';
    if (!form.location.trim()) errs.location = 'Location is required';
    setErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError('');
    if (!validate()) return;
    setBusy(true);
    try {
      const formData = new FormData();
      formData.append('category', form.category);
      formData.append('description', form.description);
      formData.append('location', form.location);
      if (form.latitude) formData.append('latitude', form.latitude);
      if (form.longitude) formData.append('longitude', form.longitude);
      if (image) formData.append('image', image);

      const created = await complaintApi.create(formData);
      navigate(`/citizen/complaints/${created.id}`);
    } catch (err) {
      setServerError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="form-page">
      <div className="card form-card">
        <h1>Report a civic issue</h1>
        <p className="muted">Describe the problem clearly — a photo helps officials verify it faster.</p>

        {serverError && <Alert>{serverError}</Alert>}

        <form onSubmit={handleSubmit}>
          <label>
            Category *
            <select value={form.category} onChange={set('category')}>
              <option value="">Select a category…</option>
              {CATEGORIES.map((c) => (
                <option key={c} value={c}>{c.replace(/_/g, ' ')}</option>
              ))}
            </select>
            {errors.category && <span className="field-error">{errors.category}</span>}
          </label>

          <label>
            Description *
            <textarea
              rows={4} maxLength={2000} required
              placeholder="What is the problem? Since when? Any relevant details…"
              value={form.description} onChange={set('description')}
            />
            {errors.description && <span className="field-error">{errors.description}</span>}
          </label>

          <label>
            Location *
            <input
              required maxLength={255}
              placeholder="e.g. 12 MG Road, near City Hospital"
              value={form.location} onChange={set('location')}
            />
            {errors.location && <span className="field-error">{errors.location}</span>}
          </label>

          <div className="form-row">
            <label>
              Latitude (optional)
              <input type="number" step="any" min="-90" max="90"
                     value={form.latitude} onChange={set('latitude')} />
            </label>
            <label>
              Longitude (optional)
              <input type="number" step="any" min="-180" max="180"
                     value={form.longitude} onChange={set('longitude')} />
            </label>
          </div>

          <label>
            Photo (optional, max 5MB)
            <div className="file-picker">
              <label className="file-btn">
                <ImageIcon size={16} /> Choose image
                <input type="file" accept="image/jpeg,image/png,image/gif,image/webp"
                       onChange={pickImage} hidden />
              </label>
              {image && <span className="file-name">{image.name}</span>}
            </div>
            {errors.image && <span className="field-error">{errors.image}</span>}
            {preview && <img src={preview} alt="Preview" className="image-preview" />}
          </label>

          <div className="form-actions">
            <button type="button" className="btn btn-secondary" onClick={() => navigate(-1)}>
              Cancel
            </button>
            <button className="btn btn-primary" disabled={busy}>
              {busy ? 'Submitting…' : 'Submit complaint'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
