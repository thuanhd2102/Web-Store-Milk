import React, { useState } from 'react';
import PopupConfirm from '../../../../shared/components/popup/PopupConfirm';
import { meBeSrc } from '../../../../shared/api/meBeSrc';
import Successful from '../../../../shared/components/popup/Successful';
import { errorMessage } from '../../../../shared/utils/errorMessage';
import PopupError from '../../../../shared/components/popup/PopupError';

const PopupDeleteProduct = ({ show, handleClose, productId }) => {
    const [showModalConfirm, setShowModalConfirm] = useState(false);
    const [showModalSuccess, setShowModalSuccess] = useState(false);
    const [error, setError] = useState("");

    /**
     * Delete product
     */
    const handleDelete = () => {
        meBeSrc.deleteProduct(productId)
            .then((res) => {
                setShowModalConfirm(false);

                if (handleClose) {
                    setTimeout(() => window.location.reload(), 150);
                }
            })
            .catch((err) => {
                console.log(err);
                setError(errorMessage(err));
                setTimeout(() => setError(""), 5000);
            });
    };
    //-----End-----//


    return (
        <>
            <PopupConfirm show={show} onHide={handleClose} message={"Bạn có chắc chắn xóa không?"} action={() => handleDelete()} textConfirm={"Xóa"} />
            <Successful show={showModalSuccess} onHide={() => setShowModalSuccess(false)} message={"Xoá thành công"} />
            <PopupError show={Boolean(error)} onHide={() => setError("")} message={error} />
        </>
    );
};

export default PopupDeleteProduct;
