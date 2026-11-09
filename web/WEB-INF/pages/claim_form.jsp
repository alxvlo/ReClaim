<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="${claimId > 0 ? 'Edit claim' : 'Claim an item'}"/>
<%@ include file="../includes/header.jsp" %>
<div class="row justify-content-center">
    <div class="col-lg-7">
        <h1 class="h3 mb-3"><c:out value="${title}"/></h1>
        <div class="card mb-3">
            <div class="card-body">
                <h2 class="h5"><a href="${ctx}/app/items/view?id=${item.id}"><c:out value="${item.itemName}"/></a></h2>
                <p class="mb-1"><c:out value="${item.description}"/></p>
                <p class="small text-muted mb-0">Found <c:out value="${item.dateDisplay}"/><c:if test="${not empty item.location}"> &middot; <c:out value="${item.location}"/></c:if></p>
            </div>
        </div>
        <form method="post" action="${ctx}/app/claims/${claimId > 0 ? 'edit' : 'new'}" class="card card-body">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <c:choose>
                <c:when test="${claimId > 0}"><input type="hidden" name="id" value="${claimId}"></c:when>
                <c:otherwise><input type="hidden" name="itemId" value="${item.id}"></c:otherwise>
            </c:choose>
            <div class="mb-3">
                <label for="explanation" class="form-label">How do you know this is yours?</label>
                <textarea class="form-control" id="explanation" name="explanation" rows="4" minlength="20" maxlength="1000" required><c:out value="${form.explanation}"/></textarea>
                <div class="form-text">Describe something only the owner would know: contents, marks, serial number. Only you and staff can read this. At least 20 characters.</div>
            </div>
            <button type="submit" class="btn btn-primary">${claimId > 0 ? 'Save changes' : 'Submit claim'}</button>
        </form>
    </div>
</div>
<%@ include file="../includes/footer.jsp" %>
