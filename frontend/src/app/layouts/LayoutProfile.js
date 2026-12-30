import React from 'react';
import Header from './header/Header';
import Footer from './footer/Footer';
import './LayoutProfile.css';
import Profile from './account/Profile';

export default function ({ Component }) {
    return (
        <div className='layout-container'>
            <Header />

            <div className='profile-main-content'>
                <Profile />
                <Component />
            </div>
            <Footer />
        </div>
    );
}
