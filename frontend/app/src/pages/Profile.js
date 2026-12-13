import React, { useCallback, useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import Header from '../components/Header';
import Footer from '../components/Footer';
import { User, MapPin, Package, LogOut, X } from 'lucide-react';
import { userService } from '../services/userService';

const Profile = () => {
  const navigate = useNavigate();
  const { user, logout, updateProfile } = useAuth();
  const [isEditing, setIsEditing] = useState(false);
  const [addresses, setAddresses] = useState([]);
  const [showAddressModal, setShowAddressModal] = useState(false);
  const [editingAddress, setEditingAddress] = useState(null);
  const [formData, setFormData] = useState({
    name: user ? `${user.firstName || ''} ${user.lastName || ''}`.trim() : '',
    email: user?.email || '',
    phone: user?.phone || '',
  });

  const [addressForm, setAddressForm] = useState({
    addressLine1: '',
    addressLine2: '',
    city: '',
    state: '',
    zipCode: '',
    country: 'India',
    isDefault: false
  });

  const loadAddresses = useCallback(async () => {
    if (!user?.id) return;
    try {
      setAddresses(await userService.getAddresses(user.id));
    } catch (error) {
      console.error('Failed to load addresses:', error);
    }
  }, [user?.id]);

  useEffect(() => {
    loadAddresses();
  }, [loadAddresses]);

  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value,
    });
  };

  const handleAddressChange = (e) => {
    const value = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    setAddressForm({
      ...addressForm,
      [e.target.name]: value,
    });
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    updateProfile(formData);
    setIsEditing(false);
  };

  const handleLogout = () => {
    logout();
    navigate('/');
  };

  const openAddressModal = (address = null) => {
    if (address) {
      setEditingAddress(address);
      setAddressForm({
        addressLine1: address.addressLine1,
        addressLine2: address.addressLine2 || '',
        city: address.city,
        state: address.state || '',
        zipCode: address.zipCode,
        country: address.country,
        isDefault: address.isDefault
      });
    } else {
      setEditingAddress(null);
      setAddressForm({
        addressLine1: '',
        addressLine2: '',
        city: '',
        state: '',
        zipCode: '',
        country: 'India',
        isDefault: false
      });
    }
    setShowAddressModal(true);
  };

  const closeAddressModal = () => {
    setShowAddressModal(false);
    setEditingAddress(null);
  };

  const handleAddressSubmit = async (e) => {
    e.preventDefault();
    try {
      if (editingAddress) {
        await userService.updateAddress(user.id, editingAddress.id, addressForm);
      } else {
        await userService.addAddress(user.id, addressForm);
      }
      await loadAddresses();
      closeAddressModal();
    } catch (error) {
      console.error('Error saving address:', error);
      alert(error.message || 'Failed to save address');
    }
  };

  const handleDeleteAddress = async (addressId) => {
    if (!window.confirm('Delete this address?')) return;
    try {
      await userService.deleteAddress(user.id, addressId);
      await loadAddresses();
    } catch (error) {
      console.error('Error deleting address:', error);
      alert(error.message || 'Failed to delete address');
    }
  };

  return (
    <div className="min-h-screen bg-cream">
      <Header />
      <div className="page-container py-6">
        <h1 className="text-3xl font-black text-ink-800 mb-6">My Account</h1>
        <div className="grid lg:grid-cols-3 gap-6">
          {/* Sidebar */}
          <div className="lg:col-span-1">
            <div className="bg-white rounded-3xl shadow-soft p-6">
              <div className="flex items-center gap-4 mb-6 pb-6 border-b border-ink-100">
                <div className="w-16 h-16 bg-lavender-100 rounded-full flex items-center justify-center">
                  <User size={32} className="text-lavender-600" />
                </div>
                <div>
                  <h2 className="font-bold text-lg">
                    {user.firstName} {user.lastName}
                  </h2>
                  <p className="text-sm text-ink-600">{user.email}</p>
                </div>
              </div>
              <nav className="space-y-2">
                <button className="w-full flex items-center gap-3 px-4 py-3 rounded-xl bg-lavender-50 text-lavender-600 font-semibold">
                  <User size={20} />Profile
                </button>
                <button onClick={() => navigate('/orders')} className="w-full flex items-center gap-3 px-4 py-3 rounded-xl hover:bg-ink-50 text-ink-700">
                  <Package size={20} />Orders
                </button>
                <button onClick={handleLogout} className="w-full flex items-center gap-3 px-4 py-3 rounded-xl hover:bg-rose-50 text-rose-600">
                  <LogOut size={20} />Logout
                </button>
              </nav>
            </div>
          </div>

          {/* Main Content */}
          <div className="lg:col-span-2">
            {/* Personal Info */}
            <div className="bg-white rounded-3xl shadow-soft p-6 mb-6">
              <div className="flex items-center justify-between mb-6">
                <h2 className="text-2xl font-extrabold">Personal Information</h2>
                {!isEditing && <button onClick={() => setIsEditing(true)} className="text-lavender-600 hover:underline font-semibold">Edit</button>}
              </div>
              {!isEditing ? (
                <div className="space-y-4">
                  <div><p className="text-sm text-ink-600 mb-1">Full Name</p><p className="font-semibold">{user.firstName} {user.lastName}</p></div>
                  <div><p className="text-sm text-ink-600 mb-1">Email</p><p className="font-semibold">{user.email}</p></div>
                  <div><p className="text-sm text-ink-600 mb-1">Phone</p><p className="font-semibold">{user.phone || 'Not provided'}</p></div>
                </div>
              ) : (
                <div className="space-y-4">
                  <div><label className="block text-sm font-semibold mb-2">Full Name</label><input type="text" name="name" value={formData.name} onChange={handleChange} className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
                  <div><label className="block text-sm font-semibold mb-2">Email</label><input type="email" name="email" value={formData.email} onChange={handleChange} className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
                  <div><label className="block text-sm font-semibold mb-2">Phone</label><input type="tel" name="phone" value={formData.phone} onChange={handleChange} className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
                  <div className="flex gap-4">
                    <button onClick={handleSubmit} className="flex-1 bg-lavender-500 text-white py-2 rounded-xl font-bold hover:bg-lavender-600">Save</button>
                    <button onClick={() => setIsEditing(false)} className="flex-1 bg-ink-200 text-ink-800 py-2 rounded-xl font-bold hover:bg-ink-300">Cancel</button>
                  </div>
                </div>
              )}
            </div>

            {/* Addresses */}
            <div className="bg-white rounded-3xl shadow-soft p-6">
              <div className="flex items-center justify-between mb-6">
                <h2 className="text-2xl font-extrabold">Saved Addresses</h2>
                <button onClick={() => openAddressModal()} className="text-lavender-600 hover:underline font-semibold">Add New</button>
              </div>
              {addresses.length > 0 ? (
                <div className="space-y-4">
                  {addresses.map(addr => (
                    <div key={addr.id} className="border border-ink-200 rounded-xl p-4">
                      <div className="flex justify-between items-start mb-2">
                        {addr.isDefault && <span className="bg-lavender-100 text-lavender-600 text-xs px-2 py-1 rounded-xl font-semibold">DEFAULT</span>}
                        <div className="flex gap-2 ml-auto">
                          <button onClick={() => openAddressModal(addr)} className="text-lavender-600 hover:underline text-sm">Edit</button>
                          <button onClick={() => handleDeleteAddress(addr.id)} className="text-rose-600 hover:underline text-sm">Delete</button>
                        </div>
                      </div>
                      <p className="font-semibold">{user.firstName} {user.lastName}</p>
                      <p className="text-ink-600">{addr.addressLine1}</p>
                      {addr.addressLine2 && <p className="text-ink-600">{addr.addressLine2}</p>}
                      <p className="text-ink-600">{addr.city}, {addr.state} {addr.zipCode}</p>
                      <p className="text-ink-600">{addr.country}</p>
                    </div>
                  ))}
                </div>
              ) : (
                <div className="text-center py-8 text-ink-500"><MapPin className="mx-auto mb-2" size={48} /><p>No saved addresses</p></div>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Address Modal */}
      {showAddressModal && (
        <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
          <div className="bg-white rounded-3xl max-w-md w-full p-6">
            <div className="flex justify-between items-center mb-4">
              <h3 className="text-xl font-bold">{editingAddress ? 'Edit' : 'Add'} Address</h3>
              <button onClick={closeAddressModal}><X size={24} /></button>
            </div>
            <div className="space-y-4">
              <div><label className="block text-sm font-semibold mb-2">Address Line 1 *</label><input type="text" name="addressLine1" value={addressForm.addressLine1} onChange={handleAddressChange} required className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
              <div><label className="block text-sm font-semibold mb-2">Address Line 2</label><input type="text" name="addressLine2" value={addressForm.addressLine2} onChange={handleAddressChange} className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
              <div className="grid grid-cols-2 gap-4">
                <div><label className="block text-sm font-semibold mb-2">City *</label><input type="text" name="city" value={addressForm.city} onChange={handleAddressChange} required className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
                <div><label className="block text-sm font-semibold mb-2">State</label><input type="text" name="state" value={addressForm.state} onChange={handleAddressChange} className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
              </div>
              <div className="grid grid-cols-2 gap-4">
                <div><label className="block text-sm font-semibold mb-2">ZIP *</label><input type="text" name="zipCode" value={addressForm.zipCode} onChange={handleAddressChange} required className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
                <div><label className="block text-sm font-semibold mb-2">Country *</label><input type="text" name="country" value={addressForm.country} onChange={handleAddressChange} required className="w-full px-4 py-2 border border-ink-200 rounded-xl focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400 focus:outline-none" /></div>
              </div>
              <div className="flex items-center gap-2">
                <input type="checkbox" id="isDefault" name="isDefault" checked={addressForm.isDefault} onChange={handleAddressChange} className="w-4 h-4" />
                <label htmlFor="isDefault" className="text-sm font-semibold">Set as default</label>
              </div>
              <div className="flex gap-4">
                <button onClick={handleAddressSubmit} className="flex-1 bg-lavender-500 text-white py-2 rounded-xl font-bold hover:bg-lavender-600">{editingAddress ? 'Update' : 'Add'}</button>
                <button onClick={closeAddressModal} className="flex-1 bg-ink-200 text-ink-800 py-2 rounded-xl font-bold hover:bg-ink-300">Cancel</button>
              </div>
            </div>
          </div>
        </div>
      )}
      <Footer />
    </div>
  );
};

export default Profile;